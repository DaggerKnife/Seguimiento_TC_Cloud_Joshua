import pandas as pd
import numpy as np

def normalize_estado(est):
    if pd.isna(est):
        return ""
    return str(est).strip().upper()

def get_yyyymm(date_val):
    if pd.isna(date_val):
        return ""
    try:
        # If it's a pandas Timestamp
        return date_val.strftime("%Y%m")
    except:
        # Try string parsing
        try:
            return pd.to_datetime(date_val).strftime("%Y%m")
        except:
            return str(date_val).replace("-", "")[:6]

try:
    print("Reading Libro Balance.xlsx...")
    xl_libro = pd.ExcelFile("Libro Balance.xlsx")
    df_pagos = xl_libro.parse("Base_Pagos")
    
    # Preprocess Libro
    df_pagos['key_desc'] = df_pagos['DESCRIPCION'].astype(str).str.strip().str.lower()
    df_pagos['key_mes'] = df_pagos['ANIO_MES_CUOTA_VW_AJUSTADO'].astype(str).str.replace(".0", "", regex=False)
    # Round monto to avoid floating point issues
    df_pagos['key_monto'] = pd.to_numeric(df_pagos['MONTO'], errors='coerce').round(0)
    
    print("Reading Seguimiento TC Cloud Base Datos.xlsx...")
    xl_seg = pd.ExcelFile("Seguimiento TC Cloud Base Datos.xlsx")
    df_compras = xl_seg.parse("Compras")
    df_cuotas = xl_seg.parse("Cuotas_Pagos")
    
    # Join Cuotas and Compras
    df_seg = pd.merge(df_cuotas, df_compras[['ID Compra', 'Nombre']], on='ID Compra', how='left')
    
    # Preprocess Seguimiento
    df_seg['key_desc'] = df_seg['Nombre'].astype(str).str.strip().str.lower()
    df_seg['key_mes'] = df_seg['Fecha Vencimiento'].apply(get_yyyymm)
    df_seg['key_monto'] = pd.to_numeric(df_seg['Monto'], errors='coerce').round(0)
    
    # To handle multiple quotas of the same purchase in the same month (rare but possible),
    # we can add a cumulative count to form a unique key
    df_pagos['dup_idx'] = df_pagos.groupby(['key_desc', 'key_mes', 'key_monto']).cumcount()
    df_seg['dup_idx'] = df_seg.groupby(['key_desc', 'key_mes', 'key_monto']).cumcount()
    
    df_pagos['join_key'] = df_pagos['key_desc'] + "_" + df_pagos['key_mes'] + "_" + df_pagos['key_monto'].astype(str) + "_" + df_pagos['dup_idx'].astype(str)
    df_seg['join_key'] = df_seg['key_desc'] + "_" + df_seg['key_mes'] + "_" + df_seg['key_monto'].astype(str) + "_" + df_seg['dup_idx'].astype(str)
    
    # Join on join_key
    df_merged = pd.merge(
        df_seg, 
        df_pagos[['join_key', 'ESTADO', 'CODIGO_TEMPORAL']], 
        on='join_key', 
        how='left',
        suffixes=('_seg', '_libro')
    )
    
    # Filter differences
    df_merged['Estado_Seguimiento'] = df_merged['Estado'].apply(normalize_estado)
    df_merged['Estado_Libro'] = df_merged['ESTADO'].apply(normalize_estado)
    
    # Identify missing matches
    df_merged['Match_Status'] = np.where(df_merged['Estado_Libro'] == "", "No encontrado en Libro", "Match")
    
    differences = []
    for idx, row in df_merged.iterrows():
        est_seg = row['Estado_Seguimiento']
        est_lib = row['Estado_Libro']
        
        if est_lib == "":
            continue # Skip those we couldn't match or were not in libro
        
        if est_seg != est_lib:
            differences.append({
                'ID Cuota Seguimiento': row['ID Cuota'],
                'Nombre / Descripción': row['Nombre'],
                'Monto': row['Monto'],
                'Mes Vencimiento (YYYYMM)': row['key_mes'],
                'Estado Actual (Seguimiento)': est_seg,
                'Estado Correcto (Libro)': est_lib,
                'Acción Requerida': f"Cambiar a {est_lib}"
            })
            
    df_diff = pd.DataFrame(differences)
    if not df_diff.empty:
        output_file = "Diferencias_Estados.xlsx"
        df_diff.to_excel(output_file, index=False)
        print(f"Archivo de diferencias generado: {output_file} con {len(df_diff)} diferencias encontradas.")
    else:
        print("No se encontraron diferencias en los estados.")
        
except Exception as e:
    print(f"Error: {e}")
    import traceback
    traceback.print_exc()
