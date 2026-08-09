import pandas as pd

try:
    print("Libro Balance sheets:")
    xl_libro = pd.ExcelFile("Libro Balance.xlsx")
    print(xl_libro.sheet_names)
    if "base_pagos" in xl_libro.sheet_names:
        df_base = xl_libro.parse("base_pagos", nrows=0)
        print("\nColumnas en base_pagos:")
        print(df_base.columns.tolist())
except Exception as e:
    print(f"Error reading Libro Balance.xlsx: {e}")

try:
    print("\nSeguimiento TC Cloud sheets:")
    xl_seg = pd.ExcelFile("Seguimiento TC Cloud Base Datos.xlsx")
    print(xl_seg.sheet_names)
    for sheet in xl_seg.sheet_names:
        df_sheet = xl_seg.parse(sheet, nrows=0)
        print(f"\nColumnas en {sheet}:")
        print(df_sheet.columns.tolist())
except Exception as e:
    print(f"Error reading Seguimiento TC Cloud Base Datos.xlsx: {e}")
