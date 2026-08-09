import pandas as pd

try:
    xl_seg = pd.ExcelFile("Seguimiento TC Cloud Base Datos.xlsx")
    df_cuotas = xl_seg.parse("Cuotas_Pagos", nrows=5)
    print("Columnas Cuotas_Pagos:")
    print(df_cuotas.columns.tolist())
    print("\nPrimeras filas:")
    print(df_cuotas.head().to_dict(orient="records"))
    
    df_compras_seg = xl_seg.parse("Compras", nrows=2)
    print("\nColumnas Compras Seguimiento:")
    print(df_compras_seg.columns.tolist())
    print("\nPrimeras filas Compras Seguimiento:")
    print(df_compras_seg.head().to_dict(orient="records"))
except Exception as e:
    print(f"Error: {e}")
