import type {
  BreakdownItem,
  CalendarCell,
  Compra,
  Cuota,
  DiccionarioItem,
  GlobalFilter,
  InstallmentPreview,
  KpiSummary,
  UserProfile,
} from './types';

const MONTH_NAMES = ['Ene', 'Feb', 'Mar', 'Abr', 'May', 'Jun', 'Jul', 'Ago', 'Sep', 'Oct', 'Nov', 'Dic'];

export function isAdminUser(user: UserProfile | null | undefined): boolean {
  return (user?.rol || '').toUpperCase() === 'ADMIN';
}

export function personasSummary(user: UserProfile | null | undefined): string {
  if (!user) return '';
  if (
    isAdminUser(user) ||
    user.personasPermitidas.some((p) => p === '*' || p.toUpperCase() === 'TODOS')
  ) {
    return 'Todas las personas';
  }
  return user.personasPermitidas.join(', ') || 'Sin personas asignadas';
}

export function normalizeId(raw: unknown): string {
  if (raw == null) return '';
  return String(raw).trim().replace(/\.0$/, '').trim();
}

export function parseMonto(raw: unknown): number {
  if (raw == null) return 0;
  if (typeof raw === 'number') return Number.isFinite(raw) ? raw : 0;
  let str = String(raw).replace(/[$€\s]/g, '');
  if (!str) return 0;
  if (str.includes('.') && str.includes(',')) {
    str = str.replace(/\./g, '').replace(',', '.');
  } else if (str.includes(',')) {
    str = str.replace(',', '.');
  }
  const n = Number(str);
  return Number.isFinite(n) ? n : 0;
}

export function isLockedStatus(estado: string): boolean {
  const u = (estado || '').trim().toUpperCase();
  return u === 'CANCELADO' || u === 'ANULADO';
}

export function formatClp(amount: number): string {
  return '$' + Math.round(amount).toLocaleString('es-CL');
}

export function formatClpDisplay(amount: number, hideAmounts: boolean): string {
  return hideAmounts ? '$ ••••••' : formatClp(amount);
}

export function formatMonthLabel(yyyyMm: string): string {
  if (!yyyyMm || yyyyMm.length < 7) return yyyyMm;
  const [y, m] = yyyyMm.split('-');
  const idx = Number(m) - 1;
  if (idx < 0 || idx > 11) return yyyyMm;
  return `${MONTH_NAMES[idx]} ${y}`;
}

export function emptyFilter(): GlobalFilter {
  return {
    anios: [],
    periodos: [],
    estados: [],
    bancos: [],
    personas: [],
    categorias: [],
    subCategorias: [],
    fechaCompraDesde: '',
    fechaCompraHasta: '',
    fechaVencDesde: '',
    fechaVencHasta: '',
    query: '',
  };
}

export function buildDefaultFilter(
  cuotas: Cuota[],
  diccionarios: DiccionarioItem[],
  currentYear = String(new Date().getFullYear())
): GlobalFilter {
  const years = Array.from(
    new Set(cuotas.map((c) => c.fechaVencimiento.slice(0, 4)).filter((y) => y.length === 4))
  ).sort();
  const targetYears = years.includes(currentYear)
    ? [currentYear]
    : years.length > 0
      ? [years[years.length - 1]]
      : [];

  const statesFromDict = diccionarios
    .filter((d) => d.tipo.toLowerCase() === 'estado' && d.habilitado.toLowerCase() === 'si')
    .map((d) => d.valor.trim().toUpperCase());
  const statesFromCuotas = cuotas.map((c) => c.estado.trim().toUpperCase());
  const activeStates = Array.from(new Set([...statesFromDict, ...statesFromCuotas])).filter(
    (st) => st && !isLockedStatus(st)
  );

  return {
    ...emptyFilter(),
    anios: targetYears,
    estados: activeStates,
  };
}

export interface CrossFilterOptions {
  anios: string[];
  periodos: string[];
  estados: string[];
  bancos: string[];
  personas: string[];
  categorias: string[];
  subCategorias: string[];
}

export function computeCrossFilterOptions(
  cuotas: Cuota[],
  selectedYears: string[],
  selectedPeriods: string[]
): CrossFilterOptions {
  const anios = Array.from(
    new Set(cuotas.map((c) => c.fechaVencimiento.slice(0, 4)).filter((y) => y.length === 4))
  ).sort((a, b) => b.localeCompare(a));

  const yearScoped =
    selectedYears.length > 0
      ? cuotas.filter((c) => selectedYears.includes(c.fechaVencimiento.slice(0, 4)))
      : cuotas;

  const periodos = Array.from(
    new Set(yearScoped.map((c) => c.fechaVencimiento.slice(0, 7)).filter((p) => p.length === 7))
  ).sort();

  const periodScoped =
    selectedPeriods.length > 0
      ? yearScoped.filter((c) => selectedPeriods.includes(c.fechaVencimiento.slice(0, 7)))
      : yearScoped;

  const distinctSorted = (arr: string[]) =>
    Array.from(new Set(arr.map((s) => s.trim()).filter(Boolean))).sort((a, b) =>
      a.localeCompare(b, 'es')
    );

  return {
    anios,
    periodos,
    estados: distinctSorted(periodScoped.map((c) => c.estado.toUpperCase())),
    bancos: distinctSorted(periodScoped.map((c) => c.banco)),
    personas: distinctSorted(periodScoped.map((c) => c.comprador)),
    categorias: distinctSorted(periodScoped.map((c) => c.categoria)),
    subCategorias: distinctSorted(periodScoped.map((c) => c.subCategoria)),
  };
}

export function pruneFilterSelections(cuotas: Cuota[], filter: GlobalFilter): GlobalFilter {
  const opts = computeCrossFilterOptions(cuotas, filter.anios, filter.periodos);
  const validPeriodos = filter.periodos.filter((p) => opts.periodos.includes(p));
  const opts2 = computeCrossFilterOptions(cuotas, filter.anios, validPeriodos);
  return {
    ...filter,
    periodos: validPeriodos,
    bancos: filter.bancos.filter((x) => opts2.bancos.includes(x)),
    personas: filter.personas.filter((x) => opts2.personas.includes(x)),
    categorias: filter.categorias.filter((x) => opts2.categorias.includes(x)),
    subCategorias: filter.subCategorias.filter((x) => opts2.subCategorias.includes(x)),
  };
}

export function filterCuotas(cuotas: Cuota[], compras: Compra[], filter: GlobalFilter): Cuota[] {
  const hasCompraRange = Boolean(filter.fechaCompraDesde || filter.fechaCompraHasta);
  const compraDateMap = new Map<string, string>();
  if (hasCompraRange) {
    for (const c of compras) compraDateMap.set(normalizeId(c.idCompra), c.fecha.slice(0, 10));
  }

  const qLower = filter.query.trim().toLowerCase();
  const fcStart = filter.fechaCompraDesde.trim();
  const fcEnd = filter.fechaCompraHasta.trim() || fcStart;
  const fvStart = filter.fechaVencDesde.trim();
  const fvEnd = filter.fechaVencHasta.trim() || fvStart;

  return cuotas.filter((c) => {
    if (hasCompraRange) {
      const fc = compraDateMap.get(normalizeId(c.idCompra)) || '';
      if (!fc) return false;
      if (fcStart && fc < fcStart) return false;
      if (fcEnd && fc > fcEnd) return false;
    }

    const v = c.fechaVencimiento.slice(0, 10);
    if (fvStart || fvEnd) {
      if (!v) return false;
      if (fvStart && v < fvStart) return false;
      if (fvEnd && v > fvEnd) return false;
    }

    if (filter.anios.length > 0 && !filter.anios.includes(v.slice(0, 4))) return false;
    if (filter.periodos.length > 0 && !filter.periodos.includes(v.slice(0, 7))) return false;
    if (filter.estados.length > 0 && !filter.estados.includes(c.estado.toUpperCase())) return false;
    if (filter.bancos.length > 0 && !filter.bancos.includes(c.banco)) return false;
    if (filter.personas.length > 0 && !filter.personas.includes(c.comprador)) return false;
    if (filter.categorias.length > 0 && !filter.categorias.includes(c.categoria)) return false;
    if (filter.subCategorias.length > 0 && !filter.subCategorias.includes(c.subCategoria)) return false;

    if (qLower) {
      const hay = `${c.nombreTransaccion} ${c.banco} ${c.comprador} ${c.categoria} ${c.subCategoria}`.toLowerCase();
      if (!hay.includes(qLower)) return false;
    }
    return true;
  });
}

export function filterCompras(
  compras: Compra[],
  filteredCuotas: Cuota[],
  filter: GlobalFilter
): Compra[] {
  const activeIds = new Set(filteredCuotas.map((q) => normalizeId(q.idCompra)));
  const qLower = filter.query.trim().toLowerCase();

  return compras.filter((c) => {
    if (!activeIds.has(normalizeId(c.idCompra))) return false;
    if (qLower) {
      const hay = `${c.nombre} ${c.banco} ${c.comprador} ${c.categoria} ${c.subCategoria}`.toLowerCase();
      if (!hay.includes(qLower)) return false;
    }
    return true;
  });
}

export function computeKpis(cuotas: Cuota[]): KpiSummary {
  let total = 0;
  let pagado = 0;
  let pendiente = 0;
  let atrasado = 0;
  let futuras = 0;
  let tx = 0;

  for (const q of cuotas) {
    const st = q.estado.trim().toUpperCase();
    if (isLockedStatus(st)) continue;
    total += q.monto;
    tx++;
    if (st === 'PAGADO' || st === 'ABONADO') pagado += q.monto;
    else if (st === 'PENDIENTE') pendiente += q.monto;
    else if (st === 'ATRASADO') atrasado += q.monto;
    else if (st === 'FUTURA') futuras += q.monto;
  }

  return { totalPeriodo: total, pagado, pendiente, atrasado, futuras, transacciones: tx };
}

export function breakdownBy(
  cuotas: Cuota[],
  keyFn: (c: Cuota) => string,
  excludeCancelled = true
): BreakdownItem[] {
  const map = new Map<string, number>();
  let grandTotal = 0;
  for (const q of cuotas) {
    if (excludeCancelled && isLockedStatus(q.estado)) continue;
    const label = keyFn(q).trim() || 'Sin asignar';
    map.set(label, (map.get(label) || 0) + q.monto);
    grandTotal += q.monto;
  }
  return Array.from(map.entries())
    .sort((a, b) => b[1] - a[1])
    .map(([label, amount]) => ({
      label,
      amount,
      percentage: grandTotal > 0 ? (amount / grandTotal) * 100 : 0,
    }));
}

export function buildCalendarByPersona(
  cuotas: Cuota[],
  maxMonths = 12
): { months: string[]; byPersona: Array<[string, Map<string, CalendarCell>]> } {
  const active = cuotas.filter((c) => !isLockedStatus(c.estado) && c.fechaVencimiento.length >= 7);
  const allMonths = Array.from(new Set(active.map((c) => c.fechaVencimiento.slice(0, 7)))).sort();
  const months = allMonths.slice(0, maxMonths);
  const monthSet = new Set(months);

  const map = new Map<string, Map<string, CalendarCell>>();
  for (const q of active) {
    const ym = q.fechaVencimiento.slice(0, 7);
    if (!monthSet.has(ym)) continue;
    const persona = q.comprador || 'Sin asignar';
    let pMap = map.get(persona);
    if (!pMap) {
      pMap = new Map();
      map.set(persona, pMap);
    }
    const cell = pMap.get(ym) || { total: 0, paid: 0, pending: 0, late: 0 };
    const st = q.estado.toUpperCase();
    cell.total += q.monto;
    if (st === 'PAGADO' || st === 'ABONADO') cell.paid += q.monto;
    else if (st === 'PENDIENTE' || st === 'FUTURA') cell.pending += q.monto;
    else if (st === 'ATRASADO') cell.late += q.monto;
    pMap.set(ym, cell);
  }

  const byPersona = Array.from(map.entries()).sort((a, b) => a[0].localeCompare(b[0], 'es'));
  return { months, byPersona };
}

export function previewInstallments(
  fechaIso: string,
  montoTotal: number,
  cuotas: number,
  mesesGracia: number
): InstallmentPreview[] {
  if (!fechaIso || montoTotal <= 0 || cuotas < 1) return [];
  const [yStr, mStr, dStr] = fechaIso.split('-');
  const y0 = Number(yStr);
  const m0 = Number(mStr);
  const d0 = Number(dStr);
  if (!y0 || !m0 || !d0) return [];

  const cuotaMonto = Math.round((montoTotal / cuotas) * 100) / 100;
  const out: InstallmentPreview[] = [];
  for (let i = 1; i <= cuotas; i++) {
    const offset = i - 1 + Math.max(0, mesesGracia);
    const totalMonths = y0 * 12 + (m0 - 1) + offset;
    const ty = Math.floor(totalMonths / 12);
    const tm = (totalMonths % 12) + 1;
    const lastDay = new Date(ty, tm, 0).getDate();
    const td = Math.min(d0, lastDay);
    const due = `${ty}-${String(tm).padStart(2, '0')}-${String(td).padStart(2, '0')}`;
    out.push({ numeroCuota: i, fechaVencimiento: due, monto: cuotaMonto });
  }
  return out;
}

export function resolveDictionaryId(
  diccionarios: DiccionarioItem[],
  tipo: string,
  valorOrId: string
): string {
  if (!valorOrId) return '';
  const byId = diccionarios.find((d) => d.id.toLowerCase() === valorOrId.toLowerCase());
  if (byId) return byId.id;
  const byVal = diccionarios.find(
    (d) =>
      d.tipo.toLowerCase() === tipo.toLowerCase() &&
      d.valor.toLowerCase() === valorOrId.toLowerCase()
  );
  return byVal ? byVal.id : valorOrId;
}

export function statusColors(estado: string): { bg: string; text: string; border: string; bar: string } {
  switch ((estado || '').trim().toUpperCase()) {
    case 'PAGADO':
      return { bg: 'bg-sky-50', text: 'text-sky-700', border: 'border-sky-200', bar: '#0284c7' };
    case 'ABONADO':
      return { bg: 'bg-emerald-50', text: 'text-emerald-700', border: 'border-emerald-200', bar: '#059669' };
    case 'PENDIENTE':
      return { bg: 'bg-amber-50', text: 'text-amber-700', border: 'border-amber-200', bar: '#d97706' };
    case 'ATRASADO':
      return { bg: 'bg-rose-50', text: 'text-rose-700', border: 'border-rose-200', bar: '#e11d48' };
    case 'FUTURA':
      return { bg: 'bg-violet-50', text: 'text-violet-700', border: 'border-violet-200', bar: '#7c3aed' };
    case 'CANCELADO':
    case 'ANULADO':
      return { bg: 'bg-slate-900', text: 'text-white', border: 'border-slate-900', bar: '#0f172a' };
    default:
      return { bg: 'bg-slate-100', text: 'text-slate-600', border: 'border-slate-200', bar: '#64748b' };
  }
}
