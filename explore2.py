import pandas as pd

try:
    xl_libro = pd.ExcelFile("Libro Balance.xlsx")
    df_pagos = xl_libro.parse("Base_Pagos", nrows=5)
    print("Columnas Base_Pagos:")
    print(df_pagos.columns.tolist())
    print("\nPrimeras 2 filas:")
    print(df_pagos.head(2).to_dict(orient="records"))
    
    df_compras = xl_libro.parse("Base_Compras", nrows=5)
    print("\nColumnas Base_Compras:")
    print(df_compras.columns.tolist())
    print("\nPrimeras 2 filas:")
    print(df_compras.head(2).to_dict(orient="records"))
except Exception as e:
    print(f"Error: {e}")
