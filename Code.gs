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
    comprasSheet.appendRow(["ID Compra", "Fecha", "Ubicacion", "Nombre", "Monto Total", "Cuotas Totales", "Monto Cuota", "Tipo", "Banco", "Comprador", "Meses Gracia", "Categoria", "Fecha Registro", "Sub Categoria"]);
  } else {
    if (comprasSheet.getLastColumn() <= 13) {
      comprasSheet.getRange(1, 14).setValue("Sub Categoria");
    }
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
  
  var dictData = getDiccionarios();
  var dictMap = {};
  for(var d=0; d<dictData.length; d++) dictMap[String(dictData[d].id).trim()] = dictData[d].valor;
  var resolveId = function(val) { return dictMap[String(val).trim()] || val; };

  var headers = data[0].map(function(h) { return String(h).trim(); });
  var results = [];
  for(var i=1; i<data.length; i++) {
    var row = data[i];
    if(!row[0]) continue;
    var obj = {};
    for(var j=0; j<headers.length; j++) {
      var val = row[j];
      if (val instanceof Date) val = Utilities.formatDate(val, ss.getSpreadsheetTimeZone(), "yyyy-MM-dd");
      
      // Resolver IDs para Banco, Comprador, Categoria, Sub Categoria
      if (headers[j] === 'Banco' || headers[j] === 'Comprador' || headers[j] === 'Categoria' || headers[j] === 'Sub Categoria') {
         val = resolveId(val);
      }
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
  
  var dictData = getDiccionarios();
  var dictMap = {};
  for(var d=0; d<dictData.length; d++) dictMap[String(dictData[d].id).trim()] = dictData[d].valor;
  var resolveId = function(val) { return dictMap[String(val).trim()] || val; };
  
  var cuotasData = cuotasSheet.getDataRange().getValues();
  var comprasData = comprasSheet.getDataRange().getValues();
  if (cuotasData.length <= 1) return [];
  
  var comprasMap = {};
  for (var i = 1; i < comprasData.length; i++) {
    var idCStr = String(comprasData[i][0]).replace(/\.0$/, '').trim();
    // 3=Nombre, 8=Banco, 9=Comprador, 11=Categoria, 13=Sub Categoria
    comprasMap[idCStr] = { 
       nombre: comprasData[i][3], 
       cuotas_totales: comprasData[i][5],
       banco: resolveId(comprasData[i][8]), 
       comprador: resolveId(comprasData[i][9]), 
       categoria: resolveId(comprasData[i][11]),
       subcategoria: resolveId(comprasData[i][13])
    };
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
      obj['Sub Categoria'] = compra.subcategoria;
      obj['Cuotas Totales'] = compra.cuotas_totales;
    } else {
      obj['Nombre Transaccion'] = 'Desconocida';
      obj['Comprador'] = 'Sin asignar';
      obj['Banco'] = 'Sin asignar';
      obj['Categoria'] = 'General';
      obj['Sub Categoria'] = '';
      obj['Cuotas Totales'] = 1;
    }
    
    // Resolver ID de Estado si fuera necesario (opcional)
    obj['Estado'] = resolveId(obj['Estado']);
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
    datos.gracia, datos.categoria, fechaReg, datos.subcategoria || ""
  ]);
  
  var baseDate = new Date(datos.fecha);
  var cuotasToInsert = [];
  for (var i = 1; i <= datos.cuotas; i++) {
    var cuotaId = Utilities.getUuid();
    var fechaVencimiento = new Date(baseDate.getTime());
    fechaVencimiento.setMonth(fechaVencimiento.getMonth() + parseInt(datos.gracia) + i - 1);
    cuotasToInsert.push([
      cuotaId, compraId, i, montoCuota, fechaVencimiento.toISOString().split('T')[0], 'PENDIENTE', ''
    ]);
  }
  if (cuotasToInsert.length > 0) {
    cuotasSheet.getRange(cuotasSheet.getLastRow() + 1, 1, cuotasToInsert.length, cuotasToInsert[0].length).setValues(cuotasToInsert);
  }
  return "Compra guardada";
}

function registrarCompraMultiple(comprasArray) {
  var ss = getSpreadsheet();
  var comprasSheet = ss.getSheetByName("Compras");
  var cuotasSheet = ss.getSheetByName("Cuotas_Pagos");
  var fechaReg = new Date().toISOString();
  
  var comprasToInsert = [];
  var cuotasToInsert = [];
  
  for(var c=0; c<comprasArray.length; c++) {
    var datos = comprasArray[c];
    var compraId = Utilities.getUuid();
    var cuotaId = Utilities.getUuid();
    
    comprasToInsert.push([
      compraId, datos.fecha, datos.ubicacion, datos.nombre, datos.monto, 
      1, datos.monto, datos.tipo, datos.banco, datos.comprador, 
      datos.gracia, datos.categoria, fechaReg, datos.subcategoria || ""
    ]);
    
    var baseDate = new Date(datos.fecha);
    var fechaVencimiento = new Date(baseDate.getTime());
    fechaVencimiento.setMonth(fechaVencimiento.getMonth() + parseInt(datos.gracia));
    
    cuotasToInsert.push([
      cuotaId, compraId, 1, datos.monto, fechaVencimiento.toISOString().split('T')[0], 'PENDIENTE', ''
    ]);
  }
  
  if (comprasToInsert.length > 0) {
    comprasSheet.getRange(comprasSheet.getLastRow() + 1, 1, comprasToInsert.length, comprasToInsert[0].length).setValues(comprasToInsert);
    cuotasSheet.getRange(cuotasSheet.getLastRow() + 1, 1, cuotasToInsert.length, cuotasToInsert[0].length).setValues(cuotasToInsert);
  }
  return "Compras múltiples guardadas";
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

function deleteComprasMasivas(idsArray) {
  if (!idsArray || idsArray.length === 0) return "No hay compras seleccionadas.";
  var ss = getSpreadsheet();
  var comprasSheet = ss.getSheetByName("Compras");
  var cuotasSheet = ss.getSheetByName("Cuotas_Pagos");
  
  var idsSet = {};
  for(var j=0; j<idsArray.length; j++) idsSet[String(idsArray[j]).trim()] = true;
  
  var cData = comprasSheet.getDataRange().getValues();
  for(var i = cData.length - 1; i >= 1; i--) {
    if(idsSet[String(cData[i][0]).replace(/\.0$/, '').trim()]) {
      comprasSheet.deleteRow(i + 1);
    }
  }
  
  var qData = cuotasSheet.getDataRange().getValues();
  for(var i = qData.length - 1; i >= 1; i--) {
    if(idsSet[String(qData[i][1]).replace(/\.0$/, '').trim()]) {
      cuotasSheet.deleteRow(i + 1);
    }
  }
  return "Se eliminaron " + idsArray.length + " compras y sus cuotas asociadas.";
}

function updateCompra(compraId, datos) {
  var ss = getSpreadsheet();
  var sheet = ss.getSheetByName("Compras");
  var data = sheet.getDataRange().getValues();
  var numCuotas = 1;
  var rowIdx = -1;
  
  for(var i = 1; i < data.length; i++) {
    if(String(data[i][0]).replace(/\.0$/, '').trim() === String(compraId)) {
      rowIdx = i + 1;
      if (datos.fecha !== undefined) sheet.getRange(rowIdx, 2).setValue(datos.fecha);
      if (datos.nombre !== undefined) sheet.getRange(rowIdx, 4).setValue(datos.nombre);
      if (datos.monto !== undefined) {
          sheet.getRange(rowIdx, 5).setValue(datos.monto);
          numCuotas = parseInt(data[i][5]) || 1;
          sheet.getRange(rowIdx, 7).setValue(datos.monto / numCuotas);
      }
      if (datos.banco !== undefined) sheet.getRange(rowIdx, 9).setValue(datos.banco);
      if (datos.comprador !== undefined) sheet.getRange(rowIdx, 10).setValue(datos.comprador);
      if (datos.gracia !== undefined) sheet.getRange(rowIdx, 11).setValue(datos.gracia);
      if (datos.categoria !== undefined) sheet.getRange(rowIdx, 12).setValue(datos.categoria);
      if (datos.subcategoria !== undefined && sheet.getLastColumn() >= 14) sheet.getRange(rowIdx, 14).setValue(datos.subcategoria);
      
      if (numCuotas === 1) numCuotas = parseInt(data[i][5]) || 1;
      break;
    }
  }
  
  if (rowIdx === -1) return "Compra no encontrada";
  
  if (datos.fecha !== undefined && datos.gracia !== undefined) {
    var cuotasSheet = ss.getSheetByName("Cuotas_Pagos");
    var qData = cuotasSheet.getDataRange().getValues();
    var baseDate = new Date(datos.fecha);
    var montoCuota = datos.monto / numCuotas;
    
    for (var i = 1; i < qData.length; i++) {
      if (String(qData[i][1]).replace(/\.0$/, '').trim() === String(compraId)) {
        var num = parseInt(qData[i][2]);
        var fechaVencimiento = new Date(baseDate.getTime());
        fechaVencimiento.setMonth(fechaVencimiento.getMonth() + parseInt(datos.gracia) + num - 1);
        
        if (datos.monto !== undefined) cuotasSheet.getRange(i + 1, 4).setValue(montoCuota);
        cuotasSheet.getRange(i + 1, 5).setValue(fechaVencimiento.toISOString().split('T')[0]);
      }
    }
  }
  
  return "Compra actualizada";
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

function onOpen() {
  var ui = SpreadsheetApp.getUi();
  ui.createMenu('Seguimiento TC')
      .addItem('Importar Compras Masivas', 'importarComprasDesdeHoja')
      .addItem('Generar Reporte Descuadres', 'generarReporteDescuadres')
      .addToUi();
}

function importarComprasDesdeHoja() {
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(10000)) {
    return { status: "error", message: "Una importación ya está en curso. Por favor, espera." };
  }
  try {
    var ss = getSpreadsheet();
    var sheet = ss.getSheetByName("Importador_Masivo");
    
    var showAlert = function(msg) {
      try {
        var ui = SpreadsheetApp.getUi();
        ui.alert(msg);
      } catch(e) {}
    };
  
  if (!sheet) {
    sheet = ss.insertSheet("Importador_Masivo");
    sheet.appendRow(["Fecha (YYYY-MM-DD)", "Ubicacion", "Nombre Compra", "Monto Total", "Cuotas", "Tipo", "Banco", "Comprador", "Meses Gracia", "Categoria", "Sub Categoria", "Estado Importación"]);
    var msg = "Se ha creado la pestaña 'Importador_Masivo' en el Google Sheets.\n\nPor favor, pega los datos desde tu Excel respetando las columnas, y luego vuelve a ejecutar la importación.";
    showAlert(msg);
    return { status: "creada", message: msg };
  }
  
  var data = sheet.getDataRange().getValues();
  if (data.length <= 1) {
    var msg2 = "No hay datos para importar en la pestaña 'Importador_Masivo'.";
    showAlert(msg2);
    return { status: "vacia", message: msg2 };
  }
  
  var dicts = getDiccionarios();
  var valToId = {};
  for (var d = 0; d < dicts.length; d++) {
    valToId[String(dicts[d].valor).toLowerCase().trim()] = dicts[d].id;
  }
  
  var findOrAddId = function(val, tipo) {
    if(!val) return "";
    var vClean = String(val).toLowerCase().trim();
    if(valToId[vClean]) return valToId[vClean];
    var newId = Utilities.getUuid();
    var dictSheet = ss.getSheetByName("Diccionarios");
    dictSheet.appendRow([newId, tipo, val, "Si", ""]);
    valToId[vClean] = newId;
    return newId;
  };
  
  var procesados = 0;
  var comprasToInsert = [];
  var cuotasToInsert = [];
  var statusUpdates = [];
  var fechaReg = new Date().toISOString();
  
  for (var i = 1; i < data.length; i++) {
    var estado = data[i][11];
    if (estado === "OK") {
      statusUpdates.push([estado]);
      continue;
    }
    
    var fecha = data[i][0];
    var ubicacion = data[i][1];
    var nombre = data[i][2];
    var monto = data[i][3];
    var cuotas = data[i][4];
    var tipo = data[i][5];
    var banco = data[i][6];
    var comprador = data[i][7];
    var gracia = data[i][8];
    var categoria = data[i][9];
    var subcategoria = data[i][10];
    
    if (!fecha || !nombre || monto === "" || monto === null) {
      statusUpdates.push([estado]);
      continue;
    }
    
    if (fecha instanceof Date) {
      fecha = Utilities.formatDate(fecha, ss.getSpreadsheetTimeZone(), "yyyy-MM-dd");
    }
    
    var compraId = Utilities.getUuid();
    var cVal = parseInt(cuotas) || 1;
    var mTotal = parseFloat(monto) || 0;
    var mCuota = mTotal / cVal;
    
    comprasToInsert.push([
      compraId, fecha, ubicacion || "No especificada", nombre, mTotal, 
      cVal, mCuota, tipo || "Crédito", findOrAddId(banco || "Genérico", "Banco"), 
      findOrAddId(comprador || "Sin Asignar", "Persona"), parseInt(gracia) || 0, 
      findOrAddId(categoria || "General", "Categoria"), fechaReg, 
      findOrAddId(subcategoria || "", "Sub Categoria Hogar")
    ]);
    
    var baseDate = new Date(fecha + 'T12:00:00Z');
    var origDay = baseDate.getDate();
    for (var k = 1; k <= cVal; k++) {
      var cuotaId = Utilities.getUuid();
      var fechaVencimiento = new Date(baseDate.getTime());
      fechaVencimiento.setDate(1); // Set to 1st to prevent month overflow
      fechaVencimiento.setMonth(baseDate.getMonth() + (parseInt(gracia) || 0) + k - 1);
      
      // Try to set back the original day, but cap at the last day of the new month
      var nextMonth = new Date(fechaVencimiento.getTime());
      nextMonth.setMonth(nextMonth.getMonth() + 1);
      nextMonth.setDate(0);
      var maxDays = nextMonth.getDate();
      fechaVencimiento.setDate(Math.min(origDay, maxDays));
      
      cuotasToInsert.push([
        cuotaId, compraId, k, mCuota, fechaVencimiento.toISOString().split('T')[0], 'PENDIENTE', ''
      ]);
    }
    
    statusUpdates.push(["OK"]);
    procesados++;
  }
  
  if (comprasToInsert.length > 0) {
    var cSheet = ss.getSheetByName("Compras");
    var neededRowsC = cSheet.getLastRow() + comprasToInsert.length - cSheet.getMaxRows();
    if (neededRowsC > 0) { cSheet.insertRowsAfter(cSheet.getMaxRows(), neededRowsC); }
    cSheet.getRange(cSheet.getLastRow() + 1, 1, comprasToInsert.length, comprasToInsert[0].length).setValues(comprasToInsert);
  }
  
  if (cuotasToInsert.length > 0) {
    var qSheet = ss.getSheetByName("Cuotas_Pagos");
    var neededRowsQ = qSheet.getLastRow() + cuotasToInsert.length - qSheet.getMaxRows();
    if (neededRowsQ > 0) { qSheet.insertRowsAfter(qSheet.getMaxRows(), neededRowsQ); }
    qSheet.getRange(qSheet.getLastRow() + 1, 1, cuotasToInsert.length, cuotasToInsert[0].length).setValues(cuotasToInsert);
  }
  
  if (statusUpdates.length > 0) {
    sheet.getRange(2, 12, statusUpdates.length, 1).setValues(statusUpdates);
  }
  
  
    var fMsg = "¡Éxito! Se han importado " + procesados + " compras correctamente.";
    showAlert(fMsg + "\n\nYa puedes revisarlas en tu Dashboard.");
    return { status: "ok", procesados: procesados, message: fMsg };
  } finally {
    lock.releaseLock();
  }
}

function migrarALlavesForaneas() {
  var ss = getSpreadsheet();
  var comprasSheet = ss.getSheetByName("Compras");
  var cuotasSheet = ss.getSheetByName("Cuotas_Pagos");
  
  var dicts = getDiccionarios();
  var valToId = {};
  for (var i = 0; i < dicts.length; i++) {
    valToId[String(dicts[i].valor).toLowerCase().trim()] = dicts[i].id;
  }
  
  var findOrAddId = function(val, tipo) {
    if(!val) return "";
    var vClean = String(val).toLowerCase().trim();
    if(valToId[vClean]) return valToId[vClean];
    // If not found, create it
    var newId = Utilities.getUuid();
    var dictSheet = ss.getSheetByName("Diccionarios");
    dictSheet.appendRow([newId, tipo, val, "Si", ""]);
    valToId[vClean] = newId;
    return newId;
  };

  var cData = comprasSheet.getDataRange().getValues();
  for (var i = 1; i < cData.length; i++) {
     // 8=Banco, 9=Comprador, 11=Categoria, 13=Sub Categoria (si existe)
     var banco = cData[i][8];
     var comprador = cData[i][9];
     var categoria = cData[i][11];
     var subcategoria = cData[i][13] || "";
     
     if (banco && !String(banco).match(/^[0-9a-f]{8}-/i)) comprasSheet.getRange(i+1, 9).setValue(findOrAddId(banco, "Banco"));
     if (comprador && !String(comprador).match(/^[0-9a-f]{8}-/i)) comprasSheet.getRange(i+1, 10).setValue(findOrAddId(comprador, "Persona"));
     if (categoria && !String(categoria).match(/^[0-9a-f]{8}-/i)) comprasSheet.getRange(i+1, 12).setValue(findOrAddId(categoria, "Categoria"));
     if (subcategoria && !String(subcategoria).match(/^[0-9a-f]{8}-/i)) comprasSheet.getRange(i+1, 14).setValue(findOrAddId(subcategoria, "Sub Categoria Hogar"));
  }
  
  var qData = cuotasSheet.getDataRange().getValues();
  for (var j = 1; j < qData.length; j++) {
     var estado = qData[j][5];
     if (estado && !String(estado).match(/^[0-9a-f]{8}-/i)) {
       // Opcional: Migrar estado a llave foranea, pero 'PAGADO' o 'PENDIENTE' es mejor dejarlo estático por simplicidad si se prefiere.
       // cuotasSheet.getRange(j+1, 6).setValue(findOrAddId(estado, "Estado"));
     }
  }
  return "Migración completada";
}

function generarReporteDescuadres() {
  var ss = getSpreadsheet();
  var comprasSheet = ss.getSheetByName("Compras");
  var cuotasSheet = ss.getSheetByName("Cuotas_Pagos");
  
  if (!comprasSheet || !cuotasSheet) return "No se encontraron las hojas.";
  
  // Crear o limpiar hoja de reporte
  var repSheet = ss.getSheetByName("Resumen_Descuadres");
  if (!repSheet) {
    repSheet = ss.insertSheet("Resumen_Descuadres");
  } else {
    repSheet.clear();
  }
  
  repSheet.appendRow(["Tipo", "ID Compra", "Fila Origen", "Problema Detectado", "Monto Actual", "Suma Cuotas / Sugerencia"]);
  repSheet.getRange("A1:F1").setFontWeight("bold").setBackground("#f3f4f6");
  
  var comprasData = comprasSheet.getDataRange().getValues();
  var cuotasData = cuotasSheet.getDataRange().getValues();
  
  var comprasMap = {};
  var rowsReport = [];
  
  // Helper para parsear números que pueden venir como texto con puntos/comas
  var parseAmount = function(val) {
    if (typeof val === 'number') return val;
    if (!val) return 0;
    var str = String(val).replace(/\$|€/g, '').replace(/\s/g, '');
    // Si tiene coma y punto, asumimos formato chileno (ej: 10.000,50)
    if (str.indexOf('.') > -1 && str.indexOf(',') > -1) {
       str = str.replace(/\./g, '').replace(/,/g, '.');
    } else if (str.indexOf(',') > -1) {
       str = str.replace(/,/g, '.');
    }
    return parseFloat(str) || 0;
  };

  for (var i = 1; i < comprasData.length; i++) {
    var idC = String(comprasData[i][0]).replace(/\.0$/, '').trim();
    if(!idC) continue;
    var rawMonto = comprasData[i][4];
    var monto = parseAmount(rawMonto);
    
    if (monto < 0) {
      rowsReport.push(["Compra", idC, i + 1, "Monto Negativo", rawMonto, "Cambiar a " + Math.abs(monto)]);
    }
    comprasMap[idC] = { rowIndex: i + 1, montoTotal: monto, sumCuotas: 0, countCuotas: 0, origMonto: rawMonto };
  }
  
  for (var j = 1; j < cuotasData.length; j++) {
    var idCuota = String(cuotasData[j][0]).trim();
    if(!idCuota) continue;
    var idCompraAsociada = String(cuotasData[j][1]).replace(/\.0$/, '').trim();
    var rawMontoCuota = cuotasData[j][3];
    var montoCuota = parseAmount(rawMontoCuota);
    
    if (montoCuota < 0) {
      rowsReport.push(["Cuota", idCuota + " (Asoc: " + idCompraAsociada.substring(0,8) + ")", j + 1, "Monto Negativo", rawMontoCuota, "Cambiar a " + Math.abs(montoCuota)]);
    }
    
    if (comprasMap[idCompraAsociada]) {
      comprasMap[idCompraAsociada].sumCuotas += Math.abs(montoCuota); // Sumamos absoluto para el cuadre
      comprasMap[idCompraAsociada].countCuotas++;
    }
  }
  
  for (var idCompra in comprasMap) {
    var compraInfo = comprasMap[idCompra];
    if (Math.abs(Math.abs(compraInfo.montoTotal) - compraInfo.sumCuotas) > 1) { // 1 peso de tolerancia
       rowsReport.push(["Descuadre", idCompra, compraInfo.rowIndex, "Total vs Cuotas no calzan", "Compra: " + compraInfo.origMonto, "Suma Cuotas: " + compraInfo.sumCuotas]);
    }
  }
  
  if (rowsReport.length > 0) {
    repSheet.getRange(2, 1, rowsReport.length, 6).setValues(rowsReport);
    repSheet.autoResizeColumns(1, 6);
    SpreadsheetApp.getUi().alert("Reporte Generado", "Se han encontrado " + rowsReport.length + " observaciones. Revisa la nueva pestaña 'Resumen_Descuadres'.", SpreadsheetApp.getUi().ButtonSet.OK);
  } else {
    repSheet.appendRow(["", "", "", "No se encontraron descuadres ni montos negativos.", "", ""]);
    SpreadsheetApp.getUi().alert("Validación Finalizada", "No se encontraron problemas. Los montos cuadran perfectamente.", SpreadsheetApp.getUi().ButtonSet.OK);
  }
  
  return "Reporte generado";
}

function repararCuotasFaltantes() {
  var ss = getSpreadsheet();
  var cSheet = ss.getSheetByName("Compras");
  var qSheet = ss.getSheetByName("Cuotas_Pagos");
  
  var cData = cSheet.getDataRange().getValues();
  var qData = qSheet.getDataRange().getValues();
  
  var comprasConCuotas = {};
  for (var i = 1; i < qData.length; i++) {
    var idC = String(qData[i][1]).replace(/\.0$/, '').trim();
    comprasConCuotas[idC] = true;
  }
  
  var cuotasToInsert = [];
  for (var j = 1; j < cData.length; j++) {
    var idCompra = String(cData[j][0]).replace(/\.0$/, '').trim();
    if (!idCompra || comprasConCuotas[idCompra]) continue;
    
    var fecha = cData[j][1];
    var mCuota = parseFloat(cData[j][6]) || 0;
    var cuotas = parseInt(cData[j][5]) || 1;
    var gracia = parseInt(cData[j][10]) || 0;
    
    var baseDate = new Date(fecha + 'T12:00:00Z');
    var origDay = baseDate.getDate();
    for (var k = 1; k <= cuotas; k++) {
      var cuotaId = Utilities.getUuid();
      var fechaVencimiento = new Date(baseDate.getTime());
      fechaVencimiento.setDate(1); // Prevent overflow
      fechaVencimiento.setMonth(baseDate.getMonth() + gracia + k - 1);
      
      var nextMonth = new Date(fechaVencimiento.getTime());
      nextMonth.setMonth(nextMonth.getMonth() + 1);
      nextMonth.setDate(0);
      var maxDays = nextMonth.getDate();
      fechaVencimiento.setDate(Math.min(origDay, maxDays));
      
      cuotasToInsert.push([
        cuotaId, idCompra, k, mCuota, fechaVencimiento.toISOString().split('T')[0], 'PENDIENTE', ''
      ]);
    }
  }
  
  if (cuotasToInsert.length > 0) {
    var max = qSheet.getMaxRows();
    var last = qSheet.getLastRow();
    var needed = last + cuotasToInsert.length - max;
    if (needed > 0) {
      qSheet.insertRowsAfter(max, needed);
    }
    qSheet.getRange(last + 1, 1, cuotasToInsert.length, cuotasToInsert[0].length).setValues(cuotasToInsert);
    SpreadsheetApp.getUi().alert("Éxito", "Se generaron " + cuotasToInsert.length + " cuotas faltantes.", SpreadsheetApp.getUi().ButtonSet.OK);
  } else {
    SpreadsheetApp.getUi().alert("Info", "No se encontraron compras sin cuotas.", SpreadsheetApp.getUi().ButtonSet.OK);
  }
}
