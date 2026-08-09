import pandas as pd
import numpy as np

print('Generando Compras_Espejo_V2.csv...')

xls = pd.ExcelFile('Libro Balance (1).xlsx')
df_compras = pd.read_excel(xls, sheet_name='Base_Compras')

def clean_money(x):
    if isinstance(x, str):
        s = x.replace('$', '').strip().replace('.', '').replace(',', '.')
        try: return float(s)
        except: return 0.0
    return float(x) if pd.notna(x) else 0.0

def extract_cuotas(x):
    try:
        s = str(x)
        if '/' in s: return int(s.split('/')[-1])
        return int(x)
    except: return 1

v2_export = pd.DataFrame()
v2_export['Fecha (YYYY-MM-DD)'] = pd.to_datetime(df_compras['FECHA_COMPRA']).dt.strftime('%Y-%m-%d')
v2_export['Ubicacion'] = df_compras['Unnamed: 0'].fillna('No especificada')
v2_export['Nombre Compra'] = df_compras['ITEM'].fillna('Sin Nombre')
v2_export['Monto Total'] = df_compras['MONTO_OPERACION'].apply(clean_money).round(0).astype(pd.Int64Dtype())
v2_export['Cuotas'] = df_compras['CUOTAS'].apply(extract_cuotas).astype(pd.Int64Dtype())
v2_export['Tipo'] = df_compras['TIPO_COMPRA'].fillna('Crédito')
v2_export['Banco'] = df_compras['BANCO'].fillna('Genérico')
v2_export['Comprador'] = df_compras['PERSONA'].fillna('Sin Asignar')
v2_export['Meses Gracia'] = df_compras['MES_DE_GRACIA_VW_AJUSTADO'].fillna(0).astype(int)

def determine_categoria(x):
    if pd.isna(x) or str(x).strip().lower() == 'otro':
        return ''
    return 'Cuentas Casa'

def determine_subcategoria(x):
    if pd.isna(x) or str(x).strip().lower() == 'otro':
        return ''
    return str(x).strip()

v2_export['Categoria'] = df_compras['SERVICIO_HOGAR'].apply(determine_categoria)
v2_export['Sub Categoria'] = df_compras['SERVICIO_HOGAR'].apply(determine_subcategoria)
v2_export['Estado Importación'] = ''

# Eliminar nulos
v2_export = v2_export[df_compras['CODIGO_REFERENCIA'].notna()]
v2_export = v2_export.drop_duplicates()

v2_export.to_csv('Compras_Espejo_V2.csv', index=False, sep=';', encoding='utf-8-sig')

print(f'Generado exitosamente con {len(v2_export)} filas.')
