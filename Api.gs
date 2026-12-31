/**
 * ============================================================================
 * Seguimiento TC - Puente API JSON Seguro Multiusuario para App Android (Api.gs)
 * ============================================================================
 * Archivo 100% independiente: NO modifica Code.gs, Index.html ni la estructura
 * de las hojas existentes (Compras, Cuotas_Pagos, Diccionarios).
 * Agrega únicamente la pestaña independiente "Usuarios" para control de acceso.
 *
 * Seguridad integrada:
 *  1. Autenticación por API_TOKEN en POST body (PropertiesService).
 *  2. Autenticación de usuario contra hoja "Usuarios" (RUT/Usuario + Password)
 *     con emisión de token de sesión firmado HMAC-SHA256 y revalidación en vivo.
 *  3. Aislamiento en servidor: usuarios CONSULTA solo reciben Compras, Cuotas y
 *     Personas de su lista "Personas_Permitidas" y tienen bloqueo de escritura.
 *  4. Modo Solo Lectura global en servidor (API_READ_ONLY).
 *  5. LockService en todas las operaciones de escritura + validación de cabeceras.
 *  6. Verificación anti-desvío de SS_ID para asegurar que Staging use la copia.
 * ============================================================================
 */

var API_VERSION = '2.3.0';
var USUARIOS_SHEET_NAME = 'Usuarios';
var SESSION_TTL_SECONDS = 30 * 24 * 60 * 60; // 30 días
var LOGIN_MAX_ATTEMPTS = 5;
var LOGIN_LOCK_SECONDS = 15 * 60; // 15 minutos

/**
 * Ejecuta esta función UNA VEZ en el Apps Script de la COPIA (Staging)
 * para generar el token de acceso, crear la hoja Usuarios y habilitar pruebas.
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
  apiEnsureUsuariosSheet_(ss);

  var token = props.getProperty('API_TOKEN');
  if (!token) {
    token = 'STC-' + Utilities.getUuid().replace(/-/g, '').substring(0, 24).toUpperCase();
    props.setProperty('API_TOKEN', token);
  }
  apiGetOrCreateSessionSecret_(props);
  props.setProperty('API_READ_ONLY', 'false');
  props.setProperty('API_ENV', 'STAGING');

  Logger.log('====================================================');
  Logger.log('API STAGING v' + API_VERSION + ' CONFIGURADA CORRECTAMENTE');
  Logger.log('Planilla conectada : ' + ss.getName());
  Logger.log('Sheet ID           : ' + ss.getId());
  Logger.log('Modo Solo Lectura  : false (escritura habilitada en Staging)');
  Logger.log('API_TOKEN          : ' + token);
  Logger.log('Hoja Usuarios      : Verificada / creada');
  Logger.log('IMPORTANTE: Abre la pestaña "Usuarios" y define la clave de "admin" y tu RUT.');
  Logger.log('====================================================');
  return token;
}

/**
 * Crea o verifica la pestaña "Usuarios" con encabezados, validaciones y filas plantilla.
 * Puedes ejecutarla manualmente en Staging o Producción sin afectar las demás hojas.
 */
function inicializarHojaUsuarios() {
  var ss = getSpreadsheet();
  var created = apiEnsureUsuariosSheet_(ss);
  Logger.log('Hoja "' + USUARIOS_SHEET_NAME + '" ' + (created ? 'CREADA con filas de ejemplo.' : 'ya existía y fue verificada.'));
  Logger.log('Planilla: ' + ss.getName());
}

/**
 * Opcional: convierte a sha256:... todas las contraseñas en texto plano de la hoja Usuarios.
 */
function hashearPasswordsUsuarios() {
  var ss = getSpreadsheet();
  var sheet = ss.getSheetByName(USUARIOS_SHEET_NAME);
  if (!sheet || sheet.getLastRow() < 2) {
    Logger.log('No hay usuarios para procesar.');
    return;
  }
  var range = sheet.getRange(2, 1, sheet.getLastRow() - 1, 7);
  var values = range.getValues();
  var count = 0;
  for (var i = 0; i < values.length; i++) {
    var rut = String(values[i][0] || '').trim();
    var pass = String(values[i][2] || '').trim();
    if (!rut || !pass) continue;
    if (pass.indexOf('sha256:') !== 0 && pass !== 'CAMBIAR_CLAVE') {
      sheet.getRange(i + 2, 3).setValue('sha256:' + apiSha256Hex_(pass));
      count++;
    }
  }
  Logger.log('Contraseñas convertidas a SHA-256: ' + count);
}

/**
 * Ejecuta esta función al pasar a PRODUCCIÓN por primera vez.
 * Mantiene API_READ_ONLY = true para validar que los KPIs coincidan 100%
 * con el Dashboard Web antes de habilitar escritura.
 */
function configurarApiSoloLectura() {
  var props = PropertiesService.getScriptProperties();
  var ss = getSpreadsheet();
  apiEnsureUsuariosSheet_(ss);

  var token = props.getProperty('API_TOKEN');
  if (!token) {
    token = 'STC-' + Utilities.getUuid().replace(/-/g, '').substring(0, 24).toUpperCase();
    props.setProperty('API_TOKEN', token);
  }
  apiGetOrCreateSessionSecret_(props);
  props.setProperty('API_READ_ONLY', 'true');
  props.setProperty('API_ENV', 'PRODUCCION');

  Logger.log('====================================================');
  Logger.log('API v' + API_VERSION + ' CONFIGURADA EN MODO SOLO LECTURA (SEGURO)');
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
 * Rota el secreto interno de sesiones (SESSION_SECRET).
 * Cierra inmediatamente todas las sesiones activas en todos los dispositivos.
 */
function rotarSessionSecret() {
  var props = PropertiesService.getScriptProperties();
  var nextSecret = 'SES-' + Utilities.getUuid().replace(/-/g, '') + Utilities.getUuid().replace(/-/g, '');
  props.setProperty('SESSION_SECRET', nextSecret);
  Logger.log('SESSION_SECRET rotado correctamente. Todas las sesiones previas fueron invalidadas.');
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
  var users = ss.getSheetByName(USUARIOS_SHEET_NAME);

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
  Logger.log('Usuarios      : ' + (users ? Math.max(0, users.getLastRow() - 1) : 0));
  Logger.log('====================================================');
}

/**
 * Punto de entrada HTTP POST para la App Android.
 * Todas las lecturas y escrituras pasan por aquí con API_TOKEN + sessionToken.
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
    var sessionToken = String(req.sessionToken || '').trim();
    var sessionSecret = apiGetOrCreateSessionSecret_(props);
    var isReadOnly = String(props.getProperty('API_READ_ONLY') || 'true').toLowerCase() === 'true';

    // 1. Ping mínimo sin filtrar metadatos sensibles a clientes no autenticados
    if (action === 'ping') {
      var authedForPing = null;
      if (sessionToken) {
        try { authedForPing = apiRequireSessionUser_(sessionToken, sessionSecret); } catch (ignoreErr) {}
      }
      if (authedForPing && authedForPing.rol === 'ADMIN') {
        return apiJsonResponse({ ok: true, data: apiGetMeta(isReadOnly, props) });
      }
      return apiJsonResponse({
        ok: true,
        data: {
          apiVersion: API_VERSION,
          env: '',
          readOnly: true,
          sheetName: 'Servidor conectado',
          sheetIdSuffix: '',
          serverTime: new Date().toISOString(),
          totalCompras: 0,
          totalCuotas: 0,
          totalDiccionarios: 0,
          totalUsuarios: 0
        }
      });
    }

    // 2. Login de usuario contra pestaña "Usuarios" con protección anti fuerza bruta
    if (action === 'login') {
      var rutInput = String(payload.rut || '').trim();
      var passInput = String(payload.password || '');
      if (!rutInput || !passInput) {
        return apiJsonResponse({ ok: false, error: 'Ingresa tu RUT/Usuario y contraseña.' });
      }
      var rutKey = apiNormalizeUserId_(rutInput);
      apiAssertLoginNotLocked_(rutKey);

      var authUser = apiAuthenticateUser_(rutInput, passInput);
      if (!authUser) {
        apiRecordLoginFailure_(rutKey);
        return apiJsonResponse({ ok: false, error: 'RUT/Usuario o contraseña incorrectos, o usuario deshabilitado.' });
      }
      apiClearLoginFailures_(rutKey);
      var issuedToken = apiCreateSessionToken_(authUser.rutNorm, sessionSecret);
      return apiJsonResponse({
        ok: true,
        data: {
          sessionToken: issuedToken,
          user: apiPublicUser_(authUser),
          meta: apiGetMeta(isReadOnly, props)
        }
      });
    }

    // 3. Todas las demás acciones requieren sesión firmada con SESSION_SECRET privado
    var currentUser = apiRequireSessionUser_(sessionToken, sessionSecret);

    // 3a. Lectura de datos filtrados por permisos del usuario
    if (action === 'getAppData') {
      var appData = getAppData();
      var filtered = apiFilterAppDataForUser_(appData, currentUser);
      filtered.meta = apiGetMeta(isReadOnly, props);
      filtered.user = apiPublicUser_(currentUser);
      return apiJsonResponse({ ok: true, data: filtered });
    }

    // 3b. Listado de usuarios (solo ADMIN, sin devolver contraseñas)
    if (action === 'getUsuarios') {
      apiRequireAdmin_(currentUser);
      return apiJsonResponse({
        ok: true,
        data: { usuarios: apiListUsersForAdmin_() }
      });
    }

    // 3c. Cambio de contraseña propia (habilitado para cualquier usuario autenticado: ADMIN o CONSULTA)
    if (action === 'changeOwnPassword') {
      var curPass = String(payload.currentPassword || '');
      var newPass = String(payload.newPassword || '');
      if (!curPass || !newPass) {
        return apiJsonResponse({ ok: false, error: 'Debes ingresar tu contraseña actual y la nueva contraseña.' });
      }
      if (newPass.trim().length < 4) {
        return apiJsonResponse({ ok: false, error: 'La nueva contraseña debe tener al menos 4 caracteres.' });
      }
      if (!apiVerifyPassword_(curPass, currentUser.passwordStored)) {
        return apiJsonResponse({ ok: false, error: 'Tu contraseña actual no es correcta.' });
      }
      var pwdLock = LockService.getScriptLock();
      if (!pwdLock.tryLock(15000)) {
        return apiJsonResponse({ ok: false, error: 'El documento está ocupado. Reintenta en unos segundos.' });
      }
      try {
        var ssPwd = getSpreadsheet();
        var userSheet = ssPwd.getSheetByName(USUARIOS_SHEET_NAME);
        if (!userSheet) throw new Error('Hoja Usuarios no encontrada.');
        var freshUser = apiFindUserByNorm_(currentUser.rutNorm);
        if (!freshUser || !freshUser.habilitado) {
          throw new Error('Usuario no encontrado o deshabilitado.');
        }
        userSheet.getRange(freshUser.rowIndex, 3).setValue('sha256:' + apiSha256Hex_(newPass));
        return apiJsonResponse({ ok: true, message: 'Contraseña actualizada correctamente.' });
      } finally {
        pwdLock.releaseLock();
      }
    }

    // 4. Acciones de escritura: exigen rol ADMIN y API_READ_ONLY = false
    apiRequireAdmin_(currentUser);

    if (isReadOnly) {
      return apiJsonResponse({
        ok: false,
        error: 'API en modo SOLO LECTURA. Habilita escritura con habilitarEscrituraApi() cuando termines de validar.'
      });
    }

    // 4a. Importación masiva desde pestaña "Importador_Masivo" (usa su propio LockService en Code.gs)
    if (action === 'importarComprasMasivas') {
      apiValidateSchemaOrThrow();
      var impRes = importarComprasDesdeHoja();
      if (!impRes || impRes.status === 'error') {
        return apiJsonResponse({
          ok: false,
          error: (impRes && impRes.message) ? impRes.message : 'Error al ejecutar la importación masiva.'
        });
      }
      return apiJsonResponse({
        ok: true,
        message: impRes.message || 'Importación masiva finalizada.',
        data: {
          status: impRes.status || 'ok',
          procesados: Number(impRes.procesados || 0)
        }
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

        case 'upsertUsuario': {
          var savedList = apiUpsertUser_(payload, currentUser);
          return apiJsonResponse({ ok: true, message: 'Usuario guardado correctamente', data: { usuarios: savedList } });
        }

        case 'deleteUsuario': {
          var targetRut = String(payload.rut || '').trim();
          var remainingList = apiDeleteUser_(targetRut, currentUser);
          return apiJsonResponse({ ok: true, message: 'Usuario eliminado', data: { usuarios: remainingList } });
        }

        default:
          return apiJsonResponse({ ok: false, error: 'Acción no reconocida: ' + action });
      }
    } finally {
      lock.releaseLock();
    }
  } catch (err) {
    var errMsg = err && err.message ? err.message : String(err);
    var errCode = err && err.code ? err.code : '';
    return apiJsonResponse({ ok: false, error: errMsg, code: errCode });
  }
}

// ============================================================================
// GESTIÓN DE HOJA "Usuarios", AUTENTICACIÓN Y FILTRADO POR PERMISOS
// ============================================================================

function apiEnsureUsuariosSheet_(ss) {
  var sheet = ss.getSheetByName(USUARIOS_SHEET_NAME);
  if (sheet) return false;

  sheet = ss.insertSheet(USUARIOS_SHEET_NAME);
  var headers = ['RUT', 'Nombre', 'Password', 'Rol', 'Personas_Permitidas', 'Habilitado', 'Notas'];
  sheet.appendRow(headers);

  var headerRange = sheet.getRange(1, 1, 1, headers.length);
  headerRange.setBackground('#0F172A').setFontColor('#FFFFFF').setFontWeight('bold');
  sheet.setFrozenRows(1);

  // Filas iniciales plantilla (sin credenciales reales en código fuente)
  sheet.appendRow(['admin', 'Administrador', 'CAMBIAR_CLAVE', 'ADMIN', '*', 'Si', 'Acceso total y gestión de usuarios']);
  sheet.appendRow(['12345678-9', 'Joshua', 'CAMBIAR_CLAVE', 'CONSULTA', 'Casa, Joshua, Boda Joshua', 'Si', 'Reemplazar por RUT real y clave']);

  // Validaciones de lista para Rol y Habilitado
  var rolRule = SpreadsheetApp.newDataValidation().requireValueInList(['ADMIN', 'CONSULTA'], true).build();
  var habRule = SpreadsheetApp.newDataValidation().requireValueInList(['Si', 'No'], true).build();
  sheet.getRange('D2:D200').setDataValidation(rolRule);
  sheet.getRange('F2:F200').setDataValidation(habRule);
  sheet.autoResizeColumns(1, headers.length);
  return true;
}

function apiNormalizeUserId_(raw) {
  return String(raw || '')
    .trim()
    .replace(/\./g, '')
    .replace(/-/g, '')
    .replace(/\s+/g, '')
    .toUpperCase();
}

function apiNormalizeText_(raw) {
  var s = String(raw || '').trim().toLowerCase();
  if (typeof s.normalize === 'function') {
    s = s.normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  }
  return s.replace(/\s+/g, ' ');
}

function apiParsePersonasList_(raw) {
  var s = String(raw || '').trim();
  if (!s) return [];
  var parts = s.split(/[,;\n]+/);
  var res = [];
  for (var i = 0; i < parts.length; i++) {
    var p = parts[i].trim();
    if (p) res.push(p);
  }
  return res;
}

function apiReadAllUsers_() {
  var ss = getSpreadsheet();
  apiEnsureUsuariosSheet_(ss);
  var sheet = ss.getSheetByName(USUARIOS_SHEET_NAME);
  if (!sheet || sheet.getLastRow() < 2) return [];

  var data = sheet.getRange(2, 1, sheet.getLastRow() - 1, 7).getValues();
  var users = [];
  for (var i = 0; i < data.length; i++) {
    var rutRaw = String(data[i][0] || '').trim();
    if (!rutRaw) continue;
    var rolRaw = String(data[i][3] || 'CONSULTA').trim().toUpperCase();
    var rol = (rolRaw === 'ADMIN') ? 'ADMIN' : 'CONSULTA';
    var habRaw = String(data[i][5] || 'Si').trim();
    var habilitado = habRaw.toLowerCase() === 'si' || habRaw.toLowerCase() === 'sí' || habRaw.toLowerCase() === 'true';
    users.push({
      rowIndex: i + 2,
      rut: rutRaw,
      rutNorm: apiNormalizeUserId_(rutRaw),
      nombre: String(data[i][1] || rutRaw).trim(),
      passwordStored: String(data[i][2] || '').trim(),
      rol: rol,
      personasPermitidas: apiParsePersonasList_(data[i][4]),
      habilitado: habilitado,
      habilitadoTexto: habilitado ? 'Si' : 'No',
      notas: String(data[i][6] || '').trim()
    });
  }
  return users;
}

function apiVerifyPassword_(inputPass, storedPass) {
  if (!storedPass || storedPass === 'CAMBIAR_CLAVE') {
    return String(inputPass) === String(storedPass);
  }
  if (storedPass.indexOf('sha256:') === 0) {
    var expectedHex = storedPass.substring(7).trim().toLowerCase();
    var actualHex = apiSha256Hex_(String(inputPass));
    return actualHex === expectedHex;
  }
  return String(inputPass) === String(storedPass);
}

function apiAuthenticateUser_(rutInput, passInput) {
  var targetNorm = apiNormalizeUserId_(rutInput);
  if (!targetNorm) return null;
  var users = apiReadAllUsers_();
  for (var i = 0; i < users.length; i++) {
    var u = users[i];
    if (u.rutNorm === targetNorm) {
      if (!u.habilitado) return null;
      if (!apiVerifyPassword_(passInput, u.passwordStored)) return null;
      return u;
    }
  }
  return null;
}

function apiFindUserByNorm_(rutNorm) {
  var users = apiReadAllUsers_();
  for (var i = 0; i < users.length; i++) {
    if (users[i].rutNorm === rutNorm) return users[i];
  }
  return null;
}

function apiPublicUser_(u) {
  return {
    rut: u.rut,
    nombre: u.nombre,
    rol: u.rol,
    personasPermitidas: u.personasPermitidas,
    habilitado: u.habilitado,
    notas: u.notas
  };
}

function apiListUsersForAdmin_() {
  var users = apiReadAllUsers_();
  var out = [];
  for (var i = 0; i < users.length; i++) {
    var u = users[i];
    out.push({
      rut: u.rut,
      nombre: u.nombre,
      rol: u.rol,
      personasPermitidas: u.personasPermitidas,
      habilitado: u.habilitadoTexto,
      notas: u.notas,
      hasPassword: Boolean(u.passwordStored)
    });
  }
  return out;
}

function apiUpsertUser_(payload, currentUser) {
  var originalRutNorm = apiNormalizeUserId_(payload.originalRut || '');
  var rutDisplay = String(payload.rut || '').trim();
  var rutNorm = apiNormalizeUserId_(rutDisplay);
  var nombre = String(payload.nombre || '').trim();
  var passwordRaw = String(payload.password || '');
  var rolRaw = String(payload.rol || 'CONSULTA').trim().toUpperCase();
  var rol = (rolRaw === 'ADMIN') ? 'ADMIN' : 'CONSULTA';
  var personasArr = Array.isArray(payload.personasPermitidas)
    ? payload.personasPermitidas
    : apiParsePersonasList_(payload.personasPermitidas);
  var personasClean = [];
  for (var i = 0; i < personasArr.length; i++) {
    var p = String(personasArr[i] || '').trim();
    if (p) personasClean.push(p);
  }
  var personasStr = (rol === 'ADMIN' && personasClean.length === 0) ? '*' : personasClean.join(', ');
  var habStr = String(payload.habilitado || 'Si').trim().toLowerCase() === 'no' ? 'No' : 'Si';
  var notas = String(payload.notas || '').trim();

  if (!rutNorm) throw new Error('Debes ingresar un RUT o nombre de usuario.');
  if (!nombre) throw new Error('Debes ingresar el nombre del usuario.');
  if (rol !== 'ADMIN' && !personasStr) {
    throw new Error('Debes seleccionar al menos una persona permitida para usuarios de Consulta.');
  }

  var ss = getSpreadsheet();
  apiEnsureUsuariosSheet_(ss);
  var sheet = ss.getSheetByName(USUARIOS_SHEET_NAME);
  var users = apiReadAllUsers_();

  var existing = null;
  var lookupKey = originalRutNorm || rutNorm;
  for (var j = 0; j < users.length; j++) {
    if (users[j].rutNorm === lookupKey) {
      existing = users[j];
      break;
    }
  }

  // Verificar duplicado si se cambia el RUT o si se crea uno nuevo
  for (var k = 0; k < users.length; k++) {
    if (users[k].rutNorm === rutNorm && (!existing || users[k].rowIndex !== existing.rowIndex)) {
      throw new Error('Ya existe otro usuario registrado con el RUT/Usuario "' + rutDisplay + '".');
    }
  }

  // Evitar que el admin actual se deshabilite o se quite el rol ADMIN a sí mismo
  if (existing && existing.rutNorm === currentUser.rutNorm) {
    if (habStr !== 'Si' || rol !== 'ADMIN') {
      throw new Error('No puedes deshabilitarte ni quitarte el rol ADMIN a tu propia sesión.');
    }
  }

  if (existing) {
    var finalPass = passwordRaw.trim()
      ? ('sha256:' + apiSha256Hex_(passwordRaw))
      : existing.passwordStored;
    if (!finalPass) throw new Error('Debes definir una contraseña para el usuario.');
    sheet.getRange(existing.rowIndex, 1, 1, 7).setValues([[
      rutDisplay, nombre, finalPass, rol, personasStr, habStr, notas
    ]]);
  } else {
    if (!passwordRaw.trim()) {
      throw new Error('Debes ingresar una contraseña para crear el nuevo usuario.');
    }
    var hashedNew = 'sha256:' + apiSha256Hex_(passwordRaw);
    sheet.appendRow([rutDisplay, nombre, hashedNew, rol, personasStr, habStr, notas]);
  }

  return apiListUsersForAdmin_();
}

function apiDeleteUser_(targetRut, currentUser) {
  var targetNorm = apiNormalizeUserId_(targetRut);
  if (!targetNorm) throw new Error('Falta RUT/Usuario a eliminar.');
  if (targetNorm === currentUser.rutNorm) {
    throw new Error('No puedes eliminar tu propio usuario administrador activo.');
  }

  var ss = getSpreadsheet();
  var sheet = ss.getSheetByName(USUARIOS_SHEET_NAME);
  if (!sheet) throw new Error('Hoja Usuarios no encontrada.');

  var users = apiReadAllUsers_();
  for (var i = 0; i < users.length; i++) {
    if (users[i].rutNorm === targetNorm) {
      sheet.deleteRow(users[i].rowIndex);
      return apiListUsersForAdmin_();
    }
  }
  throw new Error('Usuario no encontrado.');
}

function apiFilterAppDataForUser_(appData, user) {
  if (user.rol === 'ADMIN') {
    return appData;
  }

  var allowedSet = {};
  var allowAll = false;
  for (var i = 0; i < user.personasPermitidas.length; i++) {
    var raw = String(user.personasPermitidas[i] || '').trim();
    if (raw === '*' || raw.toUpperCase() === 'TODOS') {
      allowAll = true;
      break;
    }
    allowedSet[apiNormalizeText_(raw)] = true;
  }

  if (allowAll) {
    return appData;
  }

  var compras = (appData.compras || []).filter(function(c) {
    return Boolean(allowedSet[apiNormalizeText_(c['Comprador'])]);
  });

  var cuotas = (appData.cuotas || []).filter(function(q) {
    return Boolean(allowedSet[apiNormalizeText_(q['Comprador'])]);
  });

  var diccionarios = (appData.diccionarios || []).filter(function(d) {
    var tipo = String(d.tipo || '').trim().toLowerCase();
    if (tipo === 'persona') {
      return Boolean(allowedSet[apiNormalizeText_(d.valor)]);
    }
    return true;
  });

  return {
    compras: compras,
    cuotas: cuotas,
    diccionarios: diccionarios
  };
}

function apiRequireSessionUser_(sessionToken, apiToken) {
  if (!sessionToken) {
    var e1 = new Error('Sesión requerida. Inicia sesión con tu RUT y contraseña.');
    e1.code = 'SESSION_INVALID';
    throw e1;
  }
  var parsed = apiVerifySessionToken_(sessionToken, apiToken);
  if (!parsed || !parsed.sub) {
    var e2 = new Error('Tu sesión expiró o no es válida. Vuelve a iniciar sesión.');
    e2.code = 'SESSION_INVALID';
    throw e2;
  }
  var user = apiFindUserByNorm_(parsed.sub);
  if (!user || !user.habilitado) {
    var e3 = new Error('Tu usuario fue deshabilitado o eliminado. Contacta al administrador.');
    e3.code = 'SESSION_INVALID';
    throw e3;
  }
  return user;
}

function apiRequireAdmin_(user) {
  if (!user || user.rol !== 'ADMIN') {
    var e = new Error('Permiso denegado: tu cuenta es de Solo Consulta.');
    e.code = 'FORBIDDEN';
    throw e;
  }
}

function apiGetOrCreateSessionSecret_(props) {
  var sec = props.getProperty('SESSION_SECRET');
  if (!sec) {
    sec = 'SES-' + Utilities.getUuid().replace(/-/g, '') + Utilities.getUuid().replace(/-/g, '');
    props.setProperty('SESSION_SECRET', sec);
  }
  return sec;
}

function apiAssertLoginNotLocked_(rutNorm) {
  if (!rutNorm) return;
  try {
    var cache = CacheService.getScriptCache();
    var count = parseInt(cache.get('login_fail_' + rutNorm) || '0', 10);
    if (count >= LOGIN_MAX_ATTEMPTS) {
      throw new Error('Demasiados intentos fallidos. Por seguridad, intenta nuevamente en 15 minutos.');
    }
  } catch (e) {
    if (e && e.message && e.message.indexOf('Demasiados intentos') !== -1) throw e;
  }
}

function apiRecordLoginFailure_(rutNorm) {
  if (!rutNorm) return;
  try {
    var cache = CacheService.getScriptCache();
    var key = 'login_fail_' + rutNorm;
    var count = parseInt(cache.get(key) || '0', 10) + 1;
    cache.put(key, String(count), LOGIN_LOCK_SECONDS);
  } catch (ignoreErr) {}
}

function apiClearLoginFailures_(rutNorm) {
  if (!rutNorm) return;
  try {
    CacheService.getScriptCache().remove('login_fail_' + rutNorm);
  } catch (ignoreErr) {}
}

function apiCreateSessionToken_(rutNorm, secret) {
  var nowSec = Math.floor(Date.now() / 1000);
  var payloadObj = {
    sub: rutNorm,
    iat: nowSec,
    exp: nowSec + SESSION_TTL_SECONDS
  };
  var payloadB64 = Utilities.base64EncodeWebSafe(JSON.stringify(payloadObj));
  var sigHex = apiHmacSha256Hex_(payloadB64, secret);
  return payloadB64 + '.' + sigHex;
}

function apiVerifySessionToken_(token, secret) {
  var parts = String(token || '').split('.');
  if (parts.length !== 2) return null;
  var payloadB64 = parts[0];
  var sigHex = parts[1];
  var expectedHex = apiHmacSha256Hex_(payloadB64, secret);
  if (sigHex !== expectedHex) return null;

  try {
    var rawBytes = Utilities.base64DecodeWebSafe(payloadB64);
    var jsonStr = Utilities.newBlob(rawBytes).getDataAsString('UTF-8');
    var obj = JSON.parse(jsonStr);
    var nowSec = Math.floor(Date.now() / 1000);
    if (!obj.exp || obj.exp < nowSec) return null;
    return obj;
  } catch (e) {
    return null;
  }
}

function apiBytesToHex_(bytes) {
  var hex = [];
  for (var i = 0; i < bytes.length; i++) {
    var b = (bytes[i] < 0 ? bytes[i] + 256 : bytes[i]).toString(16);
    hex.push(b.length === 1 ? '0' + b : b);
  }
  return hex.join('');
}

function apiSha256Hex_(str) {
  var bytes = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, str, Utilities.Charset.UTF_8);
  return apiBytesToHex_(bytes);
}

function apiHmacSha256Hex_(data, secret) {
  var bytes = Utilities.computeHmacSha256Signature(data, secret, Utilities.Charset.UTF_8);
  return apiBytesToHex_(bytes);
}

// ============================================================================
// METADATOS Y VALIDACIONES DEFENSIVAS
// ============================================================================

function apiGetMeta(isReadOnly, props) {
  var ss = getSpreadsheet();
  var compras = ss.getSheetByName('Compras');
  var cuotas = ss.getSheetByName('Cuotas_Pagos');
  var dicts = ss.getSheetByName('Diccionarios');
  var users = ss.getSheetByName(USUARIOS_SHEET_NAME);
  return {
    apiVersion: API_VERSION,
    env: props.getProperty('API_ENV') || 'DESCONOCIDO',
    readOnly: isReadOnly,
    sheetName: ss.getName(),
    sheetIdSuffix: ss.getId().slice(-6),
    serverTime: new Date().toISOString(),
    totalCompras: compras ? Math.max(0, compras.getLastRow() - 1) : 0,
    totalCuotas: cuotas ? Math.max(0, cuotas.getLastRow() - 1) : 0,
    totalDiccionarios: dicts ? Math.max(0, dicts.getLastRow() - 1) : 0,
    totalUsuarios: users ? Math.max(0, users.getLastRow() - 1) : 0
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
