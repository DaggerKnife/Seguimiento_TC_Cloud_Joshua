/**
 * ============================================================================
 * Seguimiento TC - Puente API JSON Seguro para App Android (Api.gs)
 * ============================================================================
 * Archivo 100% independiente: NO modifica Code.gs, Index.html ni la estructura
 * del Google Sheet (Compras, Cuotas_Pagos, Diccionarios).
 *
 * Seguridad integrada:
 *  1. Autenticación obligatoria por token en POST body (PropertiesService: API_TOKEN).
 *  2. Modo Solo Lectura configurable en servidor (PropertiesService: API_READ_ONLY).
 *  3. LockService en todas las operaciones de escritura para evitar concurrencia.
 *  4. Validación defensiva de cabeceras del Sheet antes de cualquier escritura.
 *  5. Verificación anti-desvío de SS_ID para asegurar que Staging use la copia.
 * ============================================================================
 */

var API_VERSION = '1.0.0';

/**
 * Ejecuta esta función UNA VEZ en el Apps Script de la COPIA (Staging)
 * para generar el token de acceso y habilitar pruebas sobre la copia.
 */
function configurarApiStaging() {
  var props = PropertiesService.getScriptProperties();
  var activeSs = null;
  try { activeSs = SpreadsheetApp.getActiveSpreadsheet(); } catch (e) {}

  var storedSsId = props.getProperty('SS_ID');
  if (activeSs && storedSsId && storedSsId !== activeSs.getId()) {
    Logger.log('⚠️ AVISO: SS_ID apuntaba a otro archivo (' + storedSsId + '). Se limpia para usar esta copia activa: ' + activeSs.getName());
    props.deleteProperty('SS_ID');
  }

  var ss = getSpreadsheet();
  var token = props.getProperty('API_TOKEN');
  if (!token) {
    token = 'STC-' + Utilities.getUuid().replace(/-/g, '').substring(0, 24).toUpperCase();
    props.setProperty('API_TOKEN', token);
  }
  props.setProperty('API_READ_ONLY', 'false');
  props.setProperty('API_ENV', 'STAGING');

  Logger.log('====================================================');
  Logger.log('API STAGING CONFIGURADA CORRECTAMENTE');
  Logger.log('Planilla conectada : ' + ss.getName());
  Logger.log('Sheet ID           : ' + ss.getId());
  Logger.log('Modo Solo Lectura  : false (escritura habilitada en Staging)');
  Logger.log('API_TOKEN          : ' + token);
  Logger.log('====================================================');
  return token;
}

/**
 * Ejecuta esta función al pasar a PRODUCCIÓN por primera vez.
 * Mantiene API_READ_ONLY = true para validar que los KPIs coincidan 100%
 * con el Dashboard Web antes de habilitar escritura.
 */
function configurarApiSoloLectura() {
  var props = PropertiesService.getScriptProperties();
  var ss = getSpreadsheet();
  var token = props.getProperty('API_TOKEN');
  if (!token) {
    token = 'STC-' + Utilities.getUuid().replace(/-/g, '').substring(0, 24).toUpperCase();
    props.setProperty('API_TOKEN', token);
  }
  props.setProperty('API_READ_ONLY', 'true');
  props.setProperty('API_ENV', 'PRODUCCION');

  Logger.log('====================================================');
  Logger.log('API CONFIGURADA EN MODO SOLO LECTURA (SEGURO)');
  Logger.log('Planilla conectada : ' + ss.getName());
  Logger.log('Sheet ID           : ' + ss.getId());
  Logger.log('Modo Solo Lectura  : true');
  Logger.log('API_TOKEN          : ' + token);
  Logger.log('====================================================');
  return token;
}

/**
 * Habilita la escritura en API después de haber validado que los datos
 * cuadran peso a peso en Modo Solo Lectura.
 */
function habilitarEscrituraApi() {
  var props = PropertiesService.getScriptProperties();
  props.setProperty('API_READ_ONLY', 'false');
  var ss = getSpreadsheet();
  Logger.log('Escritura habilitada para: ' + ss.getName() + ' (ID: ' + ss.getId() + ')');
}

/**
 * Consulta la configuración actual, planilla enlazada y conteo de filas.
 */
function verConfiguracionApi() {
  var props = PropertiesService.getScriptProperties();
  var ss = getSpreadsheet();
  var compras = ss.getSheetByName('Compras');
  var cuotas = ss.getSheetByName('Cuotas_Pagos');
  var dicts = ss.getSheetByName('Diccionarios');

  Logger.log('====================================================');
  Logger.log('API_VERSION   : ' + API_VERSION);
  Logger.log('API_ENV       : ' + (props.getProperty('API_ENV') || 'NO_DEFINIDO'));
  Logger.log('API_READ_ONLY : ' + (props.getProperty('API_READ_ONLY') || 'true'));
  Logger.log('API_TOKEN     : ' + (props.getProperty('API_TOKEN') || '(sin configurar)'));
  Logger.log('Planilla      : ' + ss.getName());
  Logger.log('Sheet ID      : ' + ss.getId());
  Logger.log('Filas Compras : ' + (compras ? Math.max(0, compras.getLastRow() - 1) : 0));
  Logger.log('Filas Cuotas  : ' + (cuotas ? Math.max(0, cuotas.getLastRow() - 1) : 0));
  Logger.log('Diccionarios  : ' + (dicts ? Math.max(0, dicts.getLastRow() - 1) : 0));
  Logger.log('====================================================');
}

/**
 * Punto de entrada HTTP POST para la App Android.
 * Todas las lecturas y escrituras pasan por aquí con token en el cuerpo JSON.
 */
function doPost(e) {
  try {
    if (!e || !e.postData || !e.postData.contents) {
      return apiJsonResponse({ ok: false, error: 'Solicitud vacía' });
    }

    var req;
    try {
      req = JSON.parse(e.postData.contents);
    } catch (parseErr) {
      return apiJsonResponse({ ok: false, error: 'JSON inválido: ' + parseErr.message });
    }

    var props = PropertiesService.getScriptProperties();
    var expectedToken = props.getProperty('API_TOKEN');
    if (!expectedToken) {
      return apiJsonResponse({
        ok: false,
        error: 'API no inicializada. Ejecuta configurarApiStaging() o configurarApiSoloLectura() en Apps Script.'
      });
    }

    if (!req.token || String(req.token).trim() !== String(expectedToken).trim()) {
      return apiJsonResponse({ ok: false, error: 'Token inválido o no autorizado.' });
    }

    var action = String(req.action || '').trim();
    var payload = req.payload || {};
    var isReadOnly = String(props.getProperty('API_READ_ONLY') || 'true').toLowerCase() === 'true';

    // Acciones de solo lectura (no requieren Lock)
    if (action === 'ping') {
      return apiJsonResponse({ ok: true, data: apiGetMeta(isReadOnly, props) });
    }

    if (action === 'getAppData') {
      var appData = getAppData();
      appData.meta = apiGetMeta(isReadOnly, props);
      return apiJsonResponse({ ok: true, data: appData });
    }

    // Acciones de escritura: verificar modo solo lectura
    if (isReadOnly) {
      return apiJsonResponse({
        ok: false,
        error: 'API en modo SOLO LECTURA. Habilita escritura con habilitarEscrituraApi() cuando termines de validar.'
      });
    }

    // Adquirir Lock para evitar escrituras simultáneas entre Web y App Android
    var lock = LockService.getScriptLock();
    if (!lock.tryLock(15000)) {
      return apiJsonResponse({ ok: false, error: 'El documento está ocupado por otra operación. Reintenta en unos segundos.' });
    }

    try {
      apiValidateSchemaOrThrow();

      switch (action) {
        case 'registrarCompra': {
          apiValidateCompraPayload(payload);
          var msg = registrarCompra(payload);
          return apiJsonResponse({ ok: true, message: msg });
        }

        case 'registrarCompraMultiple': {
          var arr = payload.compras;
          if (!Array.isArray(arr) || arr.length < 2) {
            throw new Error('Se requieren al menos 2 ítems para un pago dividido.');
          }
          for (var i = 0; i < arr.length; i++) {
            apiValidateCompraPayload(arr[i]);
          }
          var msgMulti = registrarCompraMultiple(arr);
          return apiJsonResponse({ ok: true, message: msgMulti });
        }

        case 'updateCuotaStatus': {
          var qId = String(payload.cuotaId || '').trim();
          var newStatus = String(payload.newStatus || '').trim();
          if (!qId || !newStatus) throw new Error('Faltan cuotaId o newStatus.');
          var resSt = updateCuota(qId, { estado: newStatus });
          if (resSt === 'Cuota no encontrada') throw new Error(resSt);
          return apiJsonResponse({ ok: true, message: resSt });
        }

        case 'updateCuota': {
          var uqId = String(payload.cuotaId || '').trim();
          if (!uqId) throw new Error('Falta cuotaId.');
          var resUq = updateCuota(uqId, payload.datos || {});
          if (resUq === 'Cuota no encontrada') throw new Error(resUq);
          return apiJsonResponse({ ok: true, message: resUq });
        }

        case 'deleteCuota': {
          var dqId = String(payload.cuotaId || '').trim();
          if (!dqId) throw new Error('Falta cuotaId.');
          var resDq = deleteCuota(dqId);
          if (resDq === 'Error') throw new Error('Cuota no encontrada.');
          return apiJsonResponse({ ok: true, message: resDq });
        }

        case 'updateCompra': {
          var ucId = String(payload.compraId || '').trim();
          if (!ucId) throw new Error('Falta compraId.');
          var resUc = updateCompra(ucId, payload.datos || {});
          if (resUc === 'Compra no encontrada') throw new Error(resUc);
          return apiJsonResponse({ ok: true, message: resUc });
        }

        case 'deleteCompra': {
          var dcId = String(payload.compraId || '').trim();
          if (!dcId) throw new Error('Falta compraId.');
          var resDc = deleteCompra(dcId);
          return apiJsonResponse({ ok: true, message: resDc });
        }

        case 'updateDiccionario': {
          var dId = payload.id || '';
          var dTipo = String(payload.tipo || '').trim();
          var dValor = String(payload.valor || '').trim();
          var dHab = payload.habilitado || 'Si';
          var dIcono = payload.icono !== undefined ? payload.icono : '';
          if (!dTipo || !dValor) throw new Error('Faltan tipo o valor para el mantenedor.');
          var updatedDicts = updateDiccionario(dId, dTipo, dValor, dHab, dIcono);
          return apiJsonResponse({ ok: true, message: 'Mantenedor actualizado', data: { diccionarios: updatedDicts } });
        }

        default:
          return apiJsonResponse({ ok: false, error: 'Acción no reconocida: ' + action });
      }
    } finally {
      lock.releaseLock();
    }
  } catch (err) {
    return apiJsonResponse({ ok: false, error: err && err.message ? err.message : String(err) });
  }
}

function apiGetMeta(isReadOnly, props) {
  var ss = getSpreadsheet();
  var compras = ss.getSheetByName('Compras');
  var cuotas = ss.getSheetByName('Cuotas_Pagos');
  var dicts = ss.getSheetByName('Diccionarios');
  return {
    apiVersion: API_VERSION,
    env: props.getProperty('API_ENV') || 'DESCONOCIDO',
    readOnly: isReadOnly,
    sheetName: ss.getName(),
    sheetIdSuffix: ss.getId().slice(-6),
    serverTime: new Date().toISOString(),
    totalCompras: compras ? Math.max(0, compras.getLastRow() - 1) : 0,
    totalCuotas: cuotas ? Math.max(0, cuotas.getLastRow() - 1) : 0,
    totalDiccionarios: dicts ? Math.max(0, dicts.getLastRow() - 1) : 0
  };
}

function apiValidateSchemaOrThrow() {
  var ss = getSpreadsheet();
  var compras = ss.getSheetByName('Compras');
  var cuotas = ss.getSheetByName('Cuotas_Pagos');
  var dicts = ss.getSheetByName('Diccionarios');
  if (!compras || !cuotas || !dicts) {
    throw new Error('Esquema incompleto: faltan hojas Compras, Cuotas_Pagos o Diccionarios.');
  }
  var cHead = compras.getRange(1, 1, 1, Math.min(13, compras.getLastColumn())).getValues()[0];
  var qHead = cuotas.getRange(1, 1, 1, Math.min(7, cuotas.getLastColumn())).getValues()[0];
  if (String(cHead[0]).trim() !== 'ID Compra' || String(qHead[0]).trim() !== 'ID Cuota') {
    throw new Error('Validación defensiva fallida: los encabezados de Compras o Cuotas_Pagos no coinciden con el esquema esperado.');
  }
}

function apiValidateCompraPayload(datos) {
  if (!datos) throw new Error('Datos de compra vacíos.');
  if (!datos.nombre || !String(datos.nombre).trim()) throw new Error('Falta el nombre de la compra.');
  var monto = parseFloat(datos.monto);
  if (isNaN(monto) || monto <= 0) throw new Error('Monto inválido.');
  var cuotas = parseInt(datos.cuotas, 10);
  if (isNaN(cuotas) || cuotas < 1 || cuotas > 72) throw new Error('Cantidad de cuotas inválida.');
  if (!datos.fecha || !/^\d{4}-\d{2}-\d{2}$/.test(String(datos.fecha))) {
    throw new Error('Fecha inválida (formato esperado YYYY-MM-DD).');
  }
  datos.monto = monto;
  datos.cuotas = cuotas;
  datos.gracia = parseInt(datos.gracia, 10) || 0;
  datos.ubicacion = datos.ubicacion || 'App Android';
  datos.tipo = datos.tipo || 'Crédito';
}

function apiJsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
