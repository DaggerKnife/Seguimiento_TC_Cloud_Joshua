import pandas as pd
import json

try:
    df = pd.read_excel("Diferencias_Estados.xlsx")
    
    # We need a dictionary mapping: ID Cuota Seguimiento -> Estado Correcto (Libro)
    updates = {}
    for idx, row in df.iterrows():
        id_cuota = str(row['ID Cuota Seguimiento'])
        nuevo_estado = str(row['Estado Correcto (Libro)']).strip().upper()
        
        # Capitalize only the first letter for nicer formatting if needed, but normally it's uppercase
        # Or follow standard format, e.g. "PAGADO", "PENDIENTE"
        updates[id_cuota] = nuevo_estado
        
    # Generate the Google Apps Script code
    gs_code = f"""function bulkUpdateEstados() {{
  var updates = {json.dumps(updates, indent=4)};
  
  var ss = SpreadsheetApp.getActiveSpreadsheet() || SpreadsheetApp.openById('TU_SPREADSHEET_ID_AQUI'); // Asegúrate de estar en el script del GSheet
  var sheet = ss.getSheetByName("Cuotas_Pagos");
  if (!sheet) {{
    Logger.log("No se encontró la hoja Cuotas_Pagos");
    return;
  }}
  
  var data = sheet.getDataRange().getValues();
  var updatedCount = 0;
  
  // Asumimos que la fila 0 tiene los encabezados
  var headers = data[0].map(function(h) {{ return String(h).trim(); }});
  var idColIdx = headers.indexOf("ID Cuota");
  var estadoColIdx = headers.indexOf("Estado");
  var fechaPagoColIdx = headers.indexOf("Fecha Pago");
  
  if (idColIdx === -1 || estadoColIdx === -1) {{
    Logger.log("No se encontraron las columnas necesarias.");
    return;
  }}
  
  var today = new Date().toISOString().substring(0, 10);
  
  for (var i = 1; i < data.length; i++) {{
    var row = data[i];
    var id = String(row[idColIdx]).trim();
    
    if (updates[id]) {{
      var newStatus = updates[id];
      // Update the status in the array (only for reference, not strictly needed)
      row[estadoColIdx] = newStatus;
      
      // Update directly in the sheet (adding 1 because arrays are 0-indexed and rows are 1-indexed)
      sheet.getRange(i + 1, estadoColIdx + 1).setValue(newStatus);
      
      if (fechaPagoColIdx !== -1) {{
         if (newStatus === 'PAGADO') {{
             sheet.getRange(i + 1, fechaPagoColIdx + 1).setValue(today);
         }} else {{
             sheet.getRange(i + 1, fechaPagoColIdx + 1).setValue("");
         }}
      }}
      
      updatedCount++;
    }}
  }}
  
  Logger.log("Se actualizaron " + updatedCount + " cuotas exitosamente.");
}}
"""
    
    with open("bulk_update.gs", "w", encoding="utf-8") as f:
        f.write(gs_code)
        
    print("El script bulk_update.gs ha sido generado exitosamente.")
    
except Exception as e:
    print(f"Error: {e}")
