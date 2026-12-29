export interface DiccionarioItem {
  id: string;
  tipo: string;
  valor: string;
  habilitado: string;
  icono: string;
}

export interface Compra {
  idCompra: string;
  fecha: string;
  ubicacion: string;
  nombre: string;
  montoTotal: number;
  cuotasTotales: number;
  montoCuota: number;
  tipo: string;
  banco: string;
  comprador: string;
  mesesGracia: number;
  categoria: string;
  fechaRegistro: string;
  subCategoria: string;
}

export interface Cuota {
  idCuota: string;
  idCompra: string;
  numeroCuota: number;
  monto: number;
  fechaVencimiento: string;
  estado: string;
  fechaPago: string;
  nombreTransaccion: string;
  comprador: string;
  banco: string;
  categoria: string;
  subCategoria: string;
  cuotasTotales: number;
}

export interface ApiMeta {
  apiVersion: string;
  env: string;
  readOnly: boolean;
  sheetName: string;
  sheetIdSuffix: string;
  serverTime: string;
  totalCompras: number;
  totalCuotas: number;
  totalDiccionarios: number;
  totalUsuarios: number;
}

export interface UserProfile {
  rut: string;
  nombre: string;
  rol: 'ADMIN' | 'CONSULTA' | string;
  personasPermitidas: string[];
  habilitado: boolean;
  notas: string;
}

export interface ManagedUser {
  rut: string;
  nombre: string;
  rol: 'ADMIN' | 'CONSULTA' | string;
  personasPermitidas: string[];
  habilitado: string;
  notas: string;
  hasPassword: boolean;
}

export interface AppSnapshot {
  compras: Compra[];
  cuotas: Cuota[];
  diccionarios: DiccionarioItem[];
  meta: ApiMeta | null;
  user: UserProfile | null;
  lastSyncMillis: number;
}

export interface GlobalFilter {
  anios: string[];
  periodos: string[];
  estados: string[];
  bancos: string[];
  personas: string[];
  categorias: string[];
  subCategorias: string[];
  fechaCompraDesde: string;
  fechaCompraHasta: string;
  fechaVencDesde: string;
  fechaVencHasta: string;
  query: string;
}

export interface KpiSummary {
  totalPeriodo: number;
  pagado: number;
  pendiente: number;
  atrasado: number;
  futuras: number;
  transacciones: number;
}

export interface BreakdownItem {
  label: string;
  amount: number;
  percentage: number;
}

export interface InstallmentPreview {
  numeroCuota: number;
  fechaVencimiento: string;
  monto: number;
}

export interface CalendarCell {
  total: number;
  paid: number;
  pending: number;
  late: number;
}

export interface CreateCompraPayload {
  nombre: string;
  monto: number;
  cuotas: number;
  gracia: number;
  banco: string;
  comprador: string;
  categoria: string;
  subcategoria: string;
  fecha: string;
  ubicacion?: string;
  tipo?: string;
}

export interface UpdateCompraPayload {
  nombre: string;
  fecha: string;
  monto: number;
  gracia: number;
  banco: string;
  comprador: string;
  categoria: string;
  subcategoria: string;
}

export interface UpdateCuotaPayload {
  fechaVencimiento: string;
  monto: number;
  estado: string;
}

export interface UpsertUserPayload {
  originalRut: string;
  rut: string;
  nombre: string;
  password: string;
  rol: 'ADMIN' | 'CONSULTA';
  personasPermitidas: string[];
  habilitado: 'Si' | 'No';
  notas: string;
}
