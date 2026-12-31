import { normalizeId, parseMonto } from './finance';
import type {
  ApiMeta,
  AppSnapshot,
  Compra,
  CreateCompraPayload,
  Cuota,
  DiccionarioItem,
  ManagedUser,
  UpdateCompraPayload,
  UpdateCuotaPayload,
  UpsertUserPayload,
  UserProfile,
} from './types';

export class ApiError extends Error {
  code: string;
  constructor(message: string, code = '') {
    super(message);
    this.code = code;
  }
  get isSessionInvalid(): boolean {
    return this.code.toUpperCase() === 'SESSION_INVALID';
  }
}

interface RawResponse {
  ok?: boolean;
  error?: string;
  code?: string;
  message?: string;
  data?: Record<string, unknown>;
}

/**
 * Envía POST con Content-Type text/plain para evitar preflight CORS en Google Apps Script,
 * manteniendo compatibilidad 100% con el mismo Api.gs v2.0 que usa la app Android.
 */
async function postAction(
  rawUrl: string,
  token: string,
  sessionToken: string,
  action: string,
  payload: Record<string, unknown> = {}
): Promise<RawResponse> {
  const url = rawUrl.trim();
  const cleanToken = token.trim();
  if (!url.startsWith('https://')) {
    throw new ApiError('La URL debe comenzar con https:// (URL /exec de Apps Script).');
  }
  if (!cleanToken) {
    throw new ApiError('Debes configurar tu API_TOKEN primero.');
  }

  const body: Record<string, unknown> = {
    token: cleanToken,
    action,
    payload,
  };
  if (sessionToken.trim()) body.sessionToken = sessionToken.trim();

  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'text/plain;charset=utf-8' },
    body: JSON.stringify(body),
    redirect: 'follow',
  });

  const text = await res.text();
  const trimmed = text.trim();
  if (trimmed.startsWith('<')) {
    throw new ApiError(
      'Google devolvió HTML en lugar de JSON. Verifica que la implementación Web App tenga acceso "Cualquier persona" y que la URL termine en /exec.'
    );
  }

  let json: RawResponse;
  try {
    json = JSON.parse(trimmed) as RawResponse;
  } catch {
    throw new ApiError('Respuesta JSON inválida desde Google Apps Script.');
  }

  if (!json.ok) {
    throw new ApiError(json.error || 'Error desconocido del servidor.', json.code || '');
  }
  return json;
}

function parseMeta(raw: unknown): ApiMeta | null {
  if (!raw || typeof raw !== 'object') return null;
  const o = raw as Record<string, unknown>;
  return {
    apiVersion: String(o.apiVersion || ''),
    env: String(o.env || ''),
    readOnly: Boolean(o.readOnly ?? true),
    sheetName: String(o.sheetName || ''),
    sheetIdSuffix: String(o.sheetIdSuffix || ''),
    serverTime: String(o.serverTime || ''),
    totalCompras: Number(o.totalCompras || 0),
    totalCuotas: Number(o.totalCuotas || 0),
    totalDiccionarios: Number(o.totalDiccionarios || 0),
    totalUsuarios: Number(o.totalUsuarios || 0),
  };
}

function parseUserProfile(raw: unknown): UserProfile {
  const o = (raw || {}) as Record<string, unknown>;
  const personas = Array.isArray(o.personasPermitidas)
    ? o.personasPermitidas.map((x) => String(x).trim()).filter(Boolean)
    : [];
  return {
    rut: String(o.rut || ''),
    nombre: String(o.nombre || ''),
    rol: String(o.rol || 'CONSULTA').toUpperCase(),
    personasPermitidas: personas,
    habilitado: Boolean(o.habilitado ?? true),
    notas: String(o.notas || ''),
  };
}

function parseManagedUsers(raw: unknown): ManagedUser[] {
  if (!Array.isArray(raw)) return [];
  return raw
    .map((item) => {
      const o = (item || {}) as Record<string, unknown>;
      return {
        rut: String(o.rut || '').trim(),
        nombre: String(o.nombre || ''),
        rol: String(o.rol || 'CONSULTA').toUpperCase(),
        personasPermitidas: Array.isArray(o.personasPermitidas)
          ? o.personasPermitidas.map((x) => String(x).trim()).filter(Boolean)
          : [],
        habilitado: String(o.habilitado || 'Si'),
        notas: String(o.notas || ''),
        hasPassword: Boolean(o.hasPassword ?? true),
      };
    })
    .filter((u) => Boolean(u.rut));
}

function parseCompras(raw: unknown): Compra[] {
  if (!Array.isArray(raw)) return [];
  return raw
    .map((item) => {
      const o = (item || {}) as Record<string, unknown>;
      return {
        idCompra: normalizeId(o['ID Compra']),
        fecha: String(o['Fecha'] || '').slice(0, 10),
        ubicacion: String(o['Ubicacion'] || ''),
        nombre: String(o['Nombre'] || ''),
        montoTotal: parseMonto(o['Monto Total']),
        cuotasTotales: Math.max(1, Number(o['Cuotas Totales'] || 1)),
        montoCuota: parseMonto(o['Monto Cuota']),
        tipo: String(o['Tipo'] || 'Crédito'),
        banco: String(o['Banco'] || ''),
        comprador: String(o['Comprador'] || ''),
        mesesGracia: Number(o['Meses Gracia'] || 0),
        categoria: String(o['Categoria'] || ''),
        fechaRegistro: String(o['Fecha Registro'] || ''),
        subCategoria: String(o['Sub Categoria'] || ''),
      };
    })
    .filter((c) => Boolean(c.idCompra));
}

function parseCuotas(raw: unknown): Cuota[] {
  if (!Array.isArray(raw)) return [];
  return raw
    .map((item) => {
      const o = (item || {}) as Record<string, unknown>;
      return {
        idCuota: normalizeId(o['ID Cuota']),
        idCompra: normalizeId(o['ID Compra']),
        numeroCuota: Number(o['Numero Cuota'] || 1),
        monto: parseMonto(o['Monto']),
        fechaVencimiento: String(o['Fecha Vencimiento'] || '').slice(0, 10),
        estado: String(o['Estado'] || 'PENDIENTE').trim().toUpperCase(),
        fechaPago: String(o['Fecha Pago'] || '').slice(0, 10),
        nombreTransaccion: String(o['Nombre Transaccion'] || 'Desconocida'),
        comprador: String(o['Comprador'] || 'Sin asignar'),
        banco: String(o['Banco'] || 'Sin asignar'),
        categoria: String(o['Categoria'] || 'General'),
        subCategoria: String(o['Sub Categoria'] || ''),
        cuotasTotales: Math.max(1, Number(o['Cuotas Totales'] || 1)),
      };
    })
    .filter((q) => Boolean(q.idCuota));
}

function parseDiccionarios(raw: unknown): DiccionarioItem[] {
  if (!Array.isArray(raw)) return [];
  return raw
    .map((item) => {
      const o = (item || {}) as Record<string, unknown>;
      return {
        id: String(o.id || '').trim(),
        tipo: String(o.tipo || ''),
        valor: String(o.valor || ''),
        habilitado: String(o.habilitado || 'Si'),
        icono: String(o.icono || ''),
      };
    })
    .filter((d) => Boolean(d.id));
}

export const ApiClient = {
  async ping(url: string, token: string, sessionToken = ''): Promise<ApiMeta> {
    const resp = await postAction(url, token, sessionToken, 'ping');
    const meta = parseMeta(resp.data);
    if (!meta) throw new ApiError('Respuesta de ping sin metadatos.');
    return meta;
  },

  async login(
    url: string,
    token: string,
    rut: string,
    password: string
  ): Promise<{ sessionToken: string; user: UserProfile; meta: ApiMeta | null }> {
    const resp = await postAction(url, token, '', 'login', { rut: rut.trim(), password });
    const data = resp.data || {};
    const sessionToken = String(data.sessionToken || '').trim();
    if (!sessionToken) {
      throw new ApiError('El servidor no devolvió sessionToken. Actualiza Api.gs a v2.0.');
    }
    return {
      sessionToken,
      user: parseUserProfile(data.user),
      meta: parseMeta(data.meta),
    };
  },

  async fetchAppData(url: string, token: string, sessionToken: string): Promise<AppSnapshot> {
    const resp = await postAction(url, token, sessionToken, 'getAppData');
    const data = resp.data || {};
    return {
      compras: parseCompras(data.compras),
      cuotas: parseCuotas(data.cuotas),
      diccionarios: parseDiccionarios(data.diccionarios),
      meta: parseMeta(data.meta),
      user: data.user ? parseUserProfile(data.user) : null,
      lastSyncMillis: Date.now(),
    };
  },

  async fetchUsuarios(url: string, token: string, sessionToken: string): Promise<ManagedUser[]> {
    const resp = await postAction(url, token, sessionToken, 'getUsuarios');
    return parseManagedUsers(resp.data?.usuarios);
  },

  async upsertUsuario(
    url: string,
    token: string,
    sessionToken: string,
    req: UpsertUserPayload
  ): Promise<ManagedUser[]> {
    const resp = await postAction(url, token, sessionToken, 'upsertUsuario', { ...req });
    return parseManagedUsers(resp.data?.usuarios);
  },

  async deleteUsuario(
    url: string,
    token: string,
    sessionToken: string,
    rut: string
  ): Promise<ManagedUser[]> {
    const resp = await postAction(url, token, sessionToken, 'deleteUsuario', { rut });
    return parseManagedUsers(resp.data?.usuarios);
  },

  async changeOwnPassword(
    url: string,
    token: string,
    sessionToken: string,
    currentPassword: string,
    newPassword: string
  ): Promise<string> {
    const resp = await postAction(url, token, sessionToken, 'changeOwnPassword', {
      currentPassword,
      newPassword,
    });
    return resp.message || 'Contraseña actualizada correctamente.';
  },

  async registrarCompra(
    url: string,
    token: string,
    sessionToken: string,
    req: CreateCompraPayload
  ): Promise<string> {
    const resp = await postAction(url, token, sessionToken, 'registrarCompra', {
      ...req,
      ubicacion: req.ubicacion || 'Web App',
      tipo: req.tipo || 'Crédito',
    });
    return resp.message || 'Compra guardada';
  },

  async registrarCompraMultiple(
    url: string,
    token: string,
    sessionToken: string,
    compras: CreateCompraPayload[]
  ): Promise<string> {
    const resp = await postAction(url, token, sessionToken, 'registrarCompraMultiple', {
      compras: compras.map((c) => ({
        ...c,
        cuotas: 1,
        ubicacion: c.ubicacion || 'Web App',
        tipo: c.tipo || 'Crédito',
      })),
    });
    return resp.message || 'Compras divididas guardadas';
  },

  async updateCuotaStatus(
    url: string,
    token: string,
    sessionToken: string,
    cuotaId: string,
    newStatus: string
  ): Promise<string> {
    const resp = await postAction(url, token, sessionToken, 'updateCuotaStatus', {
      cuotaId,
      newStatus,
    });
    return resp.message || 'Estado actualizado';
  },

  async updateCuota(
    url: string,
    token: string,
    sessionToken: string,
    cuotaId: string,
    datos: UpdateCuotaPayload
  ): Promise<string> {
    const resp = await postAction(url, token, sessionToken, 'updateCuota', { cuotaId, datos });
    return resp.message || 'Cuota actualizada';
  },

  async deleteCuota(
    url: string,
    token: string,
    sessionToken: string,
    cuotaId: string
  ): Promise<string> {
    const resp = await postAction(url, token, sessionToken, 'deleteCuota', { cuotaId });
    return resp.message || 'Cuota eliminada';
  },

  async updateCompra(
    url: string,
    token: string,
    sessionToken: string,
    compraId: string,
    datos: UpdateCompraPayload
  ): Promise<string> {
    const resp = await postAction(url, token, sessionToken, 'updateCompra', { compraId, datos });
    return resp.message || 'Compra actualizada';
  },

  async deleteCompra(
    url: string,
    token: string,
    sessionToken: string,
    compraId: string
  ): Promise<string> {
    const resp = await postAction(url, token, sessionToken, 'deleteCompra', { compraId });
    return resp.message || 'Compra eliminada';
  },

  async updateDiccionario(
    url: string,
    token: string,
    sessionToken: string,
    payload: { id: string; tipo: string; valor: string; habilitado: string; icono: string }
  ): Promise<DiccionarioItem[]> {
    const resp = await postAction(url, token, sessionToken, 'updateDiccionario', payload);
    return parseDiccionarios(resp.data?.diccionarios);
  },

  async importarComprasMasivas(
    url: string,
    token: string,
    sessionToken: string
  ): Promise<{ status: string; procesados: number; message: string }> {
    const resp = await postAction(url, token, sessionToken, 'importarComprasMasivas', {});
    const data = resp.data || {};
    return {
      status: String(data.status || 'ok'),
      procesados: Number(data.procesados || 0),
      message: resp.message || 'Importación masiva finalizada.',
    };
  },
};
