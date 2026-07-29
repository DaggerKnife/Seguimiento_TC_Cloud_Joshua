function doGet(e) {
  return HtmlService.createHtmlOutputFromFile('Index')
      .setTitle('Seguimiento TC - Dashboard')
      .addMetaTag('viewport', 'width=device-width, initial-scale=1')
      .setXFrameOptionsMode(HtmlService.XFrameOptionsMode.ALLOWALL);
}

function ensureSheetsExist(ss) {
  var comprasSheet = ss.getSheetByName("Compras");
  if (!comprasSheet) {
    comprasSheet = ss.insertSheet("Compras");
    comprasSheet.appendRow(["ID Compra", "Fecha", "Ubicacion", "Nombre", "Monto Total", "Cuotas Totales", "Monto Cuota", "Tipo", "Banco", "Comprador", "Meses Gracia", "Categoria", "Fecha Registro"]);
  }
  var cuotasSheet = ss.getSheetByName("Cuotas_Pagos");
  if (!cuotasSheet) {
    cuotasSheet = ss.insertSheet("Cuotas_Pagos");
    cuotasSheet.appendRow(["ID Cuota", "ID Compra", "Numero Cuota", "Monto", "Fecha Vencimiento", "Estado", "Fecha Pago"]);
  }
  var dictSheet = ss.getSheetByName("Diccionarios");
  if (!dictSheet) {
    dictSheet = ss.insertSheet("Diccionarios");
    dictSheet.appendRow(["ID", "Tipo", "Valor", "Habilitado", "Icono"]);
    var defaults = [
      [Utilities.getUuid(), "Banco", "Banco Estado", "Si", "🏛️"],
      [Utilities.getUuid(), "Banco", "Falabella", "Si", "💳"],
      [Utilities.getUuid(), "Persona", "Dagger", "Si", "👤"],
      [Utilities.getUuid(), "Categoria", "General", "Si", "🏷️"]
    ];
    dictSheet.getRange(2, 1, defaults.length, 5).setValues(defaults);
  }
}

function getSpreadsheet() {
  var props = PropertiesService.getScriptProperties();
  var ssId = props.getProperty('SS_ID');
  var ss;
  if (ssId) { try { ss = SpreadsheetApp.openById(ssId); } catch(e) {} }
  if (!ss) { try { ss = SpreadsheetApp.getActiveSpreadsheet(); } catch(e) {} }
  if (!ss) {
    ss = SpreadsheetApp.create('Seguimiento TC Cloud Base Datos');
    props.setProperty('SS_ID', ss.getId());
  }
  ensureSheetsExist(ss);
  return ss;
}

function getDiccionarios() {
  var ss = getSpreadsheet();
  var sheet = ss.getSheetByName("Diccionarios");
  if (!sheet) return [];
  var data = sheet.getDataRange().getValues();
  var res = [];
  for(var i=1; i<data.length; i++){
    if(data[i][0]) res.push({ id: data[i][0], tipo: data[i][1], valor: data[i][2], habilitado: data[i][3], icono: data[i][4] || '' });
  }
  return res;
}

function updateDiccionario(id, tipo, valor, habilitado, icono) {
  var ss = getSpreadsheet();
  var sheet = ss.getSheetByName("Diccionarios");
  if (!id) { sheet.appendRow([Utilities.getUuid(), tipo, valor, habilitado, icono || '']); return getDiccionarios(); }
  var data = sheet.getDataRange().getValues();
  for(var i=1; i<data.length; i++){
    if(data[i][0] === id) {
      if(valor === "DELETE") sheet.deleteRow(i+1);
      else { 
         sheet.getRange(i+1, 2).setValue(tipo); 
         sheet.getRange(i+1, 3).setValue(valor); 
         sheet.getRange(i+1, 4).setValue(habilitado); 
         if (icono !== undefined) sheet.getRange(i+1, 5).setValue(icono);
      }
      break;
    }
  }
  return getDiccionarios();
}

function getCompras() {
  var ss = getSpreadsheet();
  var sheet = ss.getSheetByName("Compras");
  if(!sheet) return [];
  var data = sheet.getDataRange().getValues();
  if (data.length <= 1) return [];
  var headers = data[0].map(function(h) { return String(h).trim(); });
  var results = [];
  for(var i=1; i<data.length; i++) {
    var row = data[i];
    if(!row[0]) continue;
    var obj = {};
    for(var j=0; j<headers.length; j++) {
      var val = row[j];
      if (val instanceof Date) val = Utilities.formatDate(val, ss.getSpreadsheetTimeZone(), "yyyy-MM-dd");
      obj[headers[j]] = val;
    }
    results.push(obj);
  }
  return results;
}

function getCuotas() {
  var ss = getSpreadsheet();
  var cuotasSheet = ss.getSheetByName("Cuotas_Pagos");
  var comprasSheet = ss.getSheetByName("Compras");
  if(!cuotasSheet || !comprasSheet) return [];
  
  var cuotasData = cuotasSheet.getDataRange().getValues();
  var comprasData = comprasSheet.getDataRange().getValues();
  if (cuotasData.length <= 1) return [];
  
  var comprasMap = {};
  for (var i = 1; i < comprasData.length; i++) {
    var idCStr = String(comprasData[i][0]).replace(/\.0$/, '').trim();
    // 3=Nombre, 8=Banco, 9=Comprador, 11=Categoria
    comprasMap[idCStr] = { nombre: comprasData[i][3], banco: comprasData[i][8], comprador: comprasData[i][9], categoria: comprasData[i][11] };
  }
  
  var headers = cuotasData[0].map(function(h) { return String(h).trim(); });
  var results = [];
  
  for (var i = 1; i < cuotasData.length; i++) {
    var row = cuotasData[i];
    if(!row[0]) continue;
    var obj = {};
    for (var j = 0; j < headers.length; j++) {
      var val = row[j];
      if (val instanceof Date) val = Utilities.formatDate(val, ss.getSpreadsheetTimeZone(), "yyyy-MM-dd");
      obj[headers[j]] = val;
    }
    
    var cuotaIdStr = String(obj['ID Compra']).replace(/\.0$/, '').trim();
    var compra = comprasMap[cuotaIdStr];
    if (compra) {
      obj['Nombre Transaccion'] = compra.nombre;
      obj['Comprador'] = compra.comprador;
      obj['Banco'] = compra.banco;
      obj['Categoria'] = compra.categoria;
    } else {
      obj['Nombre Transaccion'] = 'Desconocida';
      obj['Comprador'] = 'Sin asignar';
      obj['Banco'] = 'Sin asignar';
      obj['Categoria'] = 'General';
    }
    results.push(obj);
  }
  return results;
}

function getAppData() {
  return {
    cuotas: getCuotas(),
    compras: getCompras(),
    diccionarios: getDiccionarios()
  };
}

function registrarCompra(datos) {
  var ss = getSpreadsheet();
  var comprasSheet = ss.getSheetByName("Compras");
  var cuotasSheet = ss.getSheetByName("Cuotas_Pagos");
  var compraId = Utilities.getUuid();
  var fechaReg = new Date().toISOString();
  var montoCuota = datos.monto / datos.cuotas;
  
  comprasSheet.appendRow([
    compraId, datos.fecha, datos.ubicacion, datos.nombre, datos.monto, 
    datos.cuotas, montoCuota, datos.tipo, datos.banco, datos.comprador, 
    datos.gracia, datos.categoria, fechaReg
  ]);
  
  var baseDate = new Date(datos.fecha);
  var cuotasToInsert = [];
  for (var i = 1; i <= datos.cuotas; i++) {
    var cuotaId = Utilities.getUuid();
    var fechaVencimiento = new Date(baseDate.getTime());
    fechaVencimiento.setMonth(fechaVencimiento.getMonth() + parseInt(datos.gracia) + i);
    cuotasToInsert.push([
      cuotaId, compraId, i, montoCuota, fechaVencimiento.toISOString().split('T')[0], 'PENDIENTE', ''
    ]);
  }
  if (cuotasToInsert.length > 0) {
    cuotasSheet.getRange(cuotasSheet.getLastRow() + 1, 1, cuotasToInsert.length, cuotasToInsert[0].length).setValues(cuotasToInsert);
  }
  return "Compra guardada";
}

function updateCuotaStatus(cuotaId, newStatus) {
  var ss = getSpreadsheet();
  var sheet = ss.getSheetByName("Cuotas_Pagos");
  var data = sheet.getDataRange().getValues();
  for (var i = 1; i < data.length; i++) {
    if (data[i][0] === cuotaId) {
      sheet.getRange(i + 1, 6).setValue(newStatus); 
      sheet.getRange(i + 1, 7).setValue(newStatus === 'PAGADO' ? new Date().toISOString().split('T')[0] : '');
      return "Actualizado";
    }
  }
  return "Error";
}

function deleteCompra(compraId) {
  var ss = getSpreadsheet();
  var comprasSheet = ss.getSheetByName("Compras");
  var cuotasSheet = ss.getSheetByName("Cuotas_Pagos");
  
  // Borrar de Compras
  var cData = comprasSheet.getDataRange().getValues();
  for(var i = cData.length - 1; i >= 1; i--) {
    if(String(cData[i][0]).replace(/\.0$/, '').trim() === String(compraId)) {
      comprasSheet.deleteRow(i + 1);
    }
  }
  
  // Borrar Cuotas asociadas
  var qData = cuotasSheet.getDataRange().getValues();
  for(var i = qData.length - 1; i >= 1; i--) {
    if(String(qData[i][1]).replace(/\.0$/, '').trim() === String(compraId)) {
      cuotasSheet.deleteRow(i + 1);
    }
  }
  return "Compra y cuotas eliminadas";
}

function updateCompra(compraId, datos) {
  var ss = getSpreadsheet();
  var sheet = ss.getSheetByName("Compras");
  var data = sheet.getDataRange().getValues();
  for(var i = 1; i < data.length; i++) {
    if(String(data[i][0]).replace(/\.0$/, '').trim() === String(compraId)) {
      if (datos.fecha !== undefined) sheet.getRange(i+1, 2).setValue(datos.fecha);
      if (datos.nombre !== undefined) sheet.getRange(i+1, 4).setValue(datos.nombre);
      if (datos.monto !== undefined) sheet.getRange(i+1, 5).setValue(datos.monto);
      if (datos.banco !== undefined) sheet.getRange(i+1, 9).setValue(datos.banco);
      if (datos.comprador !== undefined) sheet.getRange(i+1, 10).setValue(datos.comprador);
      if (datos.categoria !== undefined) sheet.getRange(i+1, 12).setValue(datos.categoria);
      return "Compra actualizada";
    }
  }
  return "Compra no encontrada";
}

function updateCuota(cuotaId, datos) {
  var ss = getSpreadsheet();
  var sheet = ss.getSheetByName("Cuotas_Pagos");
  var data = sheet.getDataRange().getValues();
  for(var i = 1; i < data.length; i++) {
    if(String(data[i][0]).replace(/\.0$/, '').trim() === String(cuotaId)) {
      if (datos.monto !== undefined) sheet.getRange(i+1, 4).setValue(datos.monto);
      if (datos.fechaVencimiento !== undefined) sheet.getRange(i+1, 5).setValue(datos.fechaVencimiento);
      if (datos.estado !== undefined) {
         sheet.getRange(i+1, 6).setValue(datos.estado);
         if (datos.estado === 'PAGADO' && data[i][5] !== 'PAGADO') sheet.getRange(i+1, 7).setValue(new Date().toISOString().split('T')[0]);
         else if (datos.estado !== 'PAGADO') sheet.getRange(i+1, 7).setValue('');
      }
      return "Cuota actualizada";
    }
  }
  return "Cuota no encontrada";
}

function deleteCuota(cuotaId) {
  var ss = getSpreadsheet();
  var cuotasSheet = ss.getSheetByName("Cuotas_Pagos");
  var qData = cuotasSheet.getDataRange().getValues();
  for(var i = qData.length - 1; i >= 1; i--) {
    if(String(qData[i][0]).replace(/\.0$/, '').trim() === String(cuotaId)) {
      cuotasSheet.deleteRow(i + 1);
      return "Cuota eliminada";
    }
  }
  return "Error";
}
