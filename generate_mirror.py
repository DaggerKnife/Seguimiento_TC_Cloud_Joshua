import pandas as pd
import numpy as np

print("Iniciando generación de datos puros desde Libro Balance...")

xls = pd.ExcelFile('Libro Balance (1).xlsx')
df_compras = pd.read_excel(xls, sheet_name='Base_Compras')
df_pagos = pd.read_excel(xls, sheet_name='Base_Pagos')

def clean_money(x):
    if isinstance(x, str):
        s = x.replace('$', '').strip().replace('.', '').replace(',', '.')
        try: return float(s)
        except: return 0.0
    return float(x) if pd.notna(x) else 0.0

compras_export = pd.DataFrame()
# OJO: El UUID lo mantenemos como el CODIGO_REFERENCIA para que el cruce sea 100% nativo. Si en la web necesitan un UUID, pueden regenerarlo o usar este que es único de todas formas.
compras_export['ID Compra'] = df_compras['CODIGO_REFERENCIA'].astype(str).str.replace('.0', '', regex=False)
compras_export['Fecha'] = pd.to_datetime(df_compras['FECHA_COMPRA']).dt.strftime('%Y-%m-%d')
compras_export['Ubicacion'] = df_compras['Unnamed: 0'].fillna('N/A')
compras_export['Nombre'] = df_compras['ITEM']
compras_export['Monto Total'] = df_compras['MONTO_OPERACION'].apply(clean_money).round(0).astype(pd.Int64Dtype())

def extract_cuotas(x):
    try:
        s = str(x)
        if '/' in s: return int(s.split('/')[-1])
        return int(x)
    except: return 1

compras_export['Cuotas Totales'] = df_compras['CUOTAS'].apply(extract_cuotas).astype(pd.Int64Dtype())
compras_export['Monto Cuota'] = df_compras['MONTO_CUOTA'].apply(clean_money).round(0).astype(pd.Int64Dtype())
compras_export['Tipo'] = df_compras['TIPO_COMPRA'].fillna('Crédito')
compras_export['Banco'] = df_compras['BANCO'].fillna('Desconocido')
compras_export['Comprador'] = df_compras['PERSONA'].fillna('Desconocido')
compras_export['Meses Gracia'] = df_compras['MES_DE_GRACIA_VW_AJUSTADO'].fillna(0).astype(int)
compras_export['Categoria'] = df_compras['SERVICIO_HOGAR'].fillna('General')
compras_export['Fecha Registro'] = pd.to_datetime(df_compras['FECHA_COMPRA_COPY']).dt.strftime('%Y-%m-%dT%H:%M:%S')

compras_export = compras_export[compras_export['ID Compra'] != 'nan']
compras_export = compras_export.drop_duplicates(subset=['ID Compra'], keep='first')

cuotas_export = pd.DataFrame()
df_pagos = df_pagos[df_pagos['CODIGO_TEMPORAL'].notna()]

cuotas_export['ID Cuota'] = df_pagos['CODIGO_TEMPORAL'].astype(str)
cuotas_export['ID Compra'] = cuotas_export['ID Cuota'].apply(lambda x: str(x).split('_')[0])
cuotas_export['Numero Cuota'] = cuotas_export['ID Cuota'].apply(lambda x: int(str(x).split('_')[1]) if '_' in str(x) else 1)
cuotas_export['Monto'] = df_pagos['MONTO'].apply(clean_money).round(0).astype(pd.Int64Dtype())

def format_vencimiento(ym, fecha_pago):
    try:
        if pd.isna(ym):
            return pd.to_datetime(fecha_pago).strftime('%Y-%m-%d')
        ym_str = str(int(float(ym)))
        return f"{ym_str[:4]}-{ym_str[4:]}-01"
    except:
        return pd.to_datetime(fecha_pago).strftime('%Y-%m-%d') if pd.notna(fecha_pago) else ''

cuotas_export['Fecha Vencimiento'] = df_pagos.apply(lambda row: format_vencimiento(row['ANIO_MES_CUOTA_VW_AJUSTADO'], row['FECHA_PAGO']), axis=1)

def parse_estado(x):
    if pd.isna(x): return 'PENDIENTE'
    return str(x).strip().upper()

cuotas_export['Estado'] = df_pagos['ESTADO'].apply(parse_estado)
cuotas_export['Fecha Pago'] = cuotas_export.apply(lambda row: row['Fecha Vencimiento'] if row['Estado'] == 'PAGADO' else '', axis=1)

# Guardar con formato que no se rompe en google sheets
compras_export.to_csv('Compras_Espejo.csv', index=False, sep=';', encoding='utf-8-sig')
cuotas_export.to_csv('Cuotas_Espejo.csv', index=False, sep=';', encoding='utf-8-sig')

print(f"Éxito: Se generaron Compras_Espejo.csv ({len(compras_export)} filas) y Cuotas_Espejo.csv ({len(cuotas_export)} filas).")
