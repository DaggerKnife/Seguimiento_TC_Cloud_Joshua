import pandas as pd
import numpy as np

print("Iniciando migración de datos...")

# 1. Leer el Excel
xls = pd.ExcelFile('Libro Balance.xlsx')
df_compras = pd.read_excel(xls, sheet_name='Base_Compras')
df_pagos = pd.read_excel(xls, sheet_name='Base_Pagos')

# --- 2. Procesar Compras ---
compras_export = pd.DataFrame()
compras_export['ID Compra'] = df_compras['CODIGO_REFERENCIA'].astype(str).str.replace('.0', '', regex=False)
compras_export['Fecha'] = pd.to_datetime(df_compras['FECHA_COMPRA']).dt.strftime('%Y-%m-%d')
compras_export['Ubicacion'] = df_compras['Unnamed: 0'].fillna('N/A')
compras_export['Nombre'] = df_compras['ITEM']
compras_export['Monto Total'] = df_compras['MONTO_OPERACION']

# Extraer cuotas totales de la columna 'CUOTAS' (ej: '01/06' -> 6)
def extract_cuotas(x):
    try:
        return int(str(x).split('/')[-1])
    except:
        return 1

compras_export['Cuotas Totales'] = df_compras['CUOTAS'].apply(extract_cuotas)
compras_export['Monto Cuota'] = df_compras['MONTO_CUOTA']
compras_export['Tipo'] = df_compras['TIPO_COMPRA'].fillna('Crédito')
compras_export['Banco'] = df_compras['BANCO'].fillna('Desconocido')
compras_export['Comprador'] = df_compras['PERSONA'].fillna('Desconocido')
compras_export['Meses Gracia'] = df_compras['MES_DE_GRACIA_VW_AJUSTADO'].fillna(0).astype(int)
compras_export['Categoria'] = df_compras['SERVICIO_HOGAR'].fillna('General')
compras_export['Fecha Registro'] = pd.to_datetime(df_compras['FECHA_COMPRA_COPY']).dt.strftime('%Y-%m-%dT%H:%M:%S')

# Limpiar nulos de la base original (quitar filas vacias donde ID Compra es nan)
compras_export = compras_export[compras_export['ID Compra'] != 'nan']

# --- 3. Procesar Cuotas_Pagos ---
cuotas_export = pd.DataFrame()
# Limpiar nulos
df_pagos = df_pagos[df_pagos['CODIGO_TEMPORAL'].notna()]

cuotas_export['ID Cuota'] = df_pagos['CODIGO_TEMPORAL'].astype(str)
cuotas_export['ID Compra'] = cuotas_export['ID Cuota'].apply(lambda x: str(x).split('_')[0])
cuotas_export['Numero Cuota'] = cuotas_export['ID Cuota'].apply(lambda x: str(x).split('_')[1] if '_' in str(x) else 1)
cuotas_export['Monto'] = df_pagos['MONTO']

# Fecha Vencimiento
cuotas_export['Fecha Vencimiento'] = pd.to_datetime(df_pagos['FECHA_PAGO']).dt.strftime('%Y-%m-%d')

def parse_estado(x):
    if str(x).strip().lower() == 'pagado':
        return 'PAGADO'
    return 'PENDIENTE'

cuotas_export['Estado'] = df_pagos['ESTADO'].apply(parse_estado)

# Si esta pagado, asignamos la misma fecha a Fecha Pago, si no, vacio
cuotas_export['Fecha Pago'] = cuotas_export.apply(lambda row: row['Fecha Vencimiento'] if row['Estado'] == 'PAGADO' else '', axis=1)

# --- 4. Guardar CSVs ---
compras_export.to_csv('Compras_a_Importar.csv', index=False, encoding='utf-8-sig')
cuotas_export.to_csv('Cuotas_a_Importar.csv', index=False, encoding='utf-8-sig')

print(f"Éxito: Se generaron Compras_a_Importar.csv ({len(compras_export)} filas) y Cuotas_a_Importar.csv ({len(cuotas_export)} filas).")
