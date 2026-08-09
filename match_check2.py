import pandas as pd

try:
    xl_libro = pd.ExcelFile("Libro Balance.xlsx")
    df_pagos = xl_libro.parse("Base_Pagos", nrows=5)
    df_pagos['key_desc'] = df_pagos['DESCRIPCION'].astype(str).str.strip().str.lower()
    df_pagos['key_mes'] = df_pagos['ANIO_MES_CUOTA_VW_AJUSTADO'].astype(str).str.replace(".0", "", regex=False)
    df_pagos['key_monto'] = pd.to_numeric(df_pagos['MONTO'], errors='coerce').round(0)
    
    print(df_pagos[['key_desc', 'key_mes', 'key_monto']].head())
except Exception as e:
    print(f"Error: {e}")
