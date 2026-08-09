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
        return date_val.strftime("%Y%m")
    except:
        try:
            return pd.to_datetime(date_val).strftime("%Y%m")
        except:
            return str(date_val).replace("-", "")[:6]

try:
    xl_libro = pd.ExcelFile("Libro Balance.xlsx")
    df_pagos = xl_libro.parse("Base_Pagos")
    df_pagos['key_desc'] = df_pagos['DESCRIPCION'].astype(str).str.strip().str.lower()
    df_pagos['key_mes'] = df_pagos['ANIO_MES_CUOTA_VW_AJUSTADO'].astype(str).str.replace(".0", "", regex=False)
    df_pagos['key_monto'] = pd.to_numeric(df_pagos['MONTO'], errors='coerce').round(0).fillna(0).astype(int)
    
    xl_seg = pd.ExcelFile("Seguimiento TC Cloud Base Datos.xlsx")
    df_compras = xl_seg.parse("Compras")
    df_cuotas = xl_seg.parse("Cuotas_Pagos")
    df_seg = pd.merge(df_cuotas, df_compras[['ID Compra', 'Nombre']], on='ID Compra', how='left')
    
    df_seg['key_desc'] = df_seg['Nombre'].astype(str).str.strip().str.lower()
    df_seg['key_mes'] = df_seg['Fecha Vencimiento'].apply(get_yyyymm)
    df_seg['key_monto'] = pd.to_numeric(df_seg['Monto'], errors='coerce').round(0).fillna(0).astype(int)
    
    df_pagos = df_pagos.sort_values(by=['key_desc', 'key_mes', 'key_monto'])
    df_seg = df_seg.sort_values(by=['key_desc', 'key_mes', 'key_monto'])
    
    df_pagos['dup_idx'] = df_pagos.groupby(['key_desc', 'key_mes', 'key_monto']).cumcount()
    df_seg['dup_idx'] = df_seg.groupby(['key_desc', 'key_mes', 'key_monto']).cumcount()
    
    df_pagos['join_key'] = df_pagos['key_desc'] + "_" + df_pagos['key_mes'] + "_" + df_pagos['key_monto'].astype(str) + "_" + df_pagos['dup_idx'].astype(str)
    df_seg['join_key'] = df_seg['key_desc'] + "_" + df_seg['key_mes'] + "_" + df_seg['key_monto'].astype(str) + "_" + df_seg['dup_idx'].astype(str)
    
    df_merged = pd.merge(
        df_seg, 
        df_pagos[['join_key', 'ESTADO', 'CODIGO_TEMPORAL']], 
        on='join_key', 
        how='left',
        suffixes=('_seg', '_libro')
    )
    
    df_merged['Estado_Seguimiento'] = df_merged['Estado'].apply(normalize_estado)
    df_merged['Estado_Libro'] = df_merged['ESTADO'].apply(normalize_estado)
    
    print(f"Total cuotas en Seguimiento: {len(df_seg)}")
    print(f"Total cuotas en Libro: {len(df_pagos)}")
    print(f"Cuotas con match: {df_merged['ESTADO'].notna().sum()}")
    print(f"Cuotas sin match: {df_merged['ESTADO'].isna().sum()}")
    
    differences = []
    for idx, row in df_merged.iterrows():
        est_seg = row['Estado_Seguimiento']
        est_lib = row['Estado_Libro']
        
        if est_lib == "":
            continue # Skip those we couldn't match
        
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
