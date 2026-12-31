import { formatClp, formatMonthLabel, isLockedStatus, personasSummary } from './finance';
import type { Cuota, GlobalFilter, UserProfile } from './types';

export interface SummaryImageResult {
  blob: Blob;
  dataUrl: string;
  fileName: string;
  caption: string;
}

interface StatusPaletteEntry {
  bg: string;
  fg: string;
  border: string;
  bar: string;
}

const STATUS_STYLE: Record<string, StatusPaletteEntry> = {
  PAGADO: { bg: '#E0F2FE', fg: '#0284C7', border: '#BAE6FD', bar: '#0284C7' },
  ABONADO: { bg: '#ECFDF5', fg: '#059669', border: '#A7F3D0', bar: '#059669' },
  ABONO: { bg: '#ECFDF5', fg: '#059669', border: '#A7F3D0', bar: '#059669' },
  PENDIENTE: { bg: '#FFFBEB', fg: '#D97706', border: '#FDE68A', bar: '#D97706' },
  ATRASADO: { bg: '#FEF2F2', fg: '#DC2626', border: '#FECACA', bar: '#DC2626' },
  FUTURA: { bg: '#FAF5FF', fg: '#7E22CE', border: '#E9D5FF', bar: '#7E22CE' },
  CANCELADO: { bg: '#E2E8F0', fg: '#111827', border: '#CBD5E1', bar: '#475569' },
  ANULADO: { bg: '#E2E8F0', fg: '#111827', border: '#CBD5E1', bar: '#475569' },
};

const DEFAULT_STATUS_STYLE: StatusPaletteEntry = {
  bg: '#F1F5F9',
  fg: '#475569',
  border: '#E2E8F0',
  bar: '#64748B',
};

const CHART_PALETTE = [
  '#0284C7',
  '#059669',
  '#7C3AED',
  '#D97706',
  '#E11D48',
  '#0891B2',
  '#4F46E5',
  '#64748B',
];

const FULL_MONTHS = [
  'Enero',
  'Febrero',
  'Marzo',
  'Abril',
  'Mayo',
  'Junio',
  'Julio',
  'Agosto',
  'Septiembre',
  'Octubre',
  'Noviembre',
  'Diciembre',
];

const FONT_STACK =
  '"Inter", "Segoe UI", -apple-system, BlinkMacSystemFont, Roboto, "Helvetica Neue", Arial, sans-serif';

function getStatusPalette(estado: string): StatusPaletteEntry {
  return STATUS_STYLE[(estado || '').trim().toUpperCase()] || DEFAULT_STATUS_STYLE;
}

function formatFullMonth(yyyyMm: string): string {
  if (!yyyyMm || yyyyMm.length < 7) return yyyyMm;
  const [y, m] = yyyyMm.split('-');
  const idx = Number(m) - 1;
  if (idx < 0 || idx > 11) return yyyyMm;
  return `${FULL_MONTHS[idx]} ${y}`;
}

function formatTodayCl(): string {
  const d = new Date();
  const dd = String(d.getDate()).padStart(2, '0');
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  return `${dd}-${mm}-${d.getFullYear()}`;
}

function sanitizeFileSlug(raw: string): string {
  return raw
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/[^a-zA-Z0-9_-]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, 40) || 'resumen';
}

function resolvePersonaTitle(
  cuotas: Cuota[],
  filter: GlobalFilter,
  currentUser: UserProfile | null
): string {
  if (filter.personas.length === 1) return filter.personas[0];
  if (filter.personas.length > 1) {
    return filter.personas.length <= 3
      ? filter.personas.join(', ')
      : `${filter.personas.slice(0, 2).join(', ')} +${filter.personas.length - 2}`;
  }
  const distinct = Array.from(new Set(cuotas.map((c) => c.comprador.trim()).filter(Boolean)));
  if (distinct.length === 1) return distinct[0];
  if (currentUser && currentUser.rol.toUpperCase() !== 'ADMIN') {
    const s = personasSummary(currentUser);
    if (s) return s;
  }
  return 'Todas las personas';
}

function resolvePeriodLabel(cuotas: Cuota[], filter: GlobalFilter): string {
  if (filter.periodos.length === 1) return formatFullMonth(filter.periodos[0]);
  if (filter.periodos.length > 1) {
    const sorted = [...filter.periodos].sort();
    return sorted.length <= 2
      ? sorted.map(formatMonthLabel).join(', ')
      : `${formatMonthLabel(sorted[0])} – ${formatMonthLabel(sorted[sorted.length - 1])}`;
  }
  if (filter.fechaVencDesde || filter.fechaVencHasta) {
    return `${filter.fechaVencDesde || '...'} a ${filter.fechaVencHasta || '...'}`;
  }
  if (filter.anios.length === 1) return `Año ${filter.anios[0]}`;
  if (filter.anios.length > 1) return `Años ${filter.anios.join(', ')}`;
  const months = Array.from(
    new Set(cuotas.map((c) => c.fechaVencimiento.slice(0, 7)).filter((m) => m.length === 7))
  ).sort();
  if (months.length === 1) return formatFullMonth(months[0]);
  return 'Todos los períodos';
}

function resolveBankLabel(cuotas: Cuota[], filter: GlobalFilter): string {
  if (filter.bancos.length === 1) return filter.bancos[0];
  if (filter.bancos.length > 1) {
    return filter.bancos.length <= 2
      ? filter.bancos.join(', ')
      : `${filter.bancos[0]} +${filter.bancos.length - 1}`;
  }
  const distinct = Array.from(new Set(cuotas.map((c) => c.banco.trim()).filter(Boolean)));
  if (distinct.length === 1) return distinct[0];
  return 'Todas las tarjetas';
}

function itemTypeLabel(q: Cuota): string {
  const cat = (q.categoria || 'General').trim();
  const sub = (q.subCategoria || '').trim();
  if (sub && sub.toLowerCase() !== cat.toLowerCase()) {
    return `${cat} · ${sub}`;
  }
  return cat;
}

function roundRectPath(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number
) {
  const rad = Math.max(0, Math.min(r, w / 2, h / 2));
  ctx.beginPath();
  ctx.moveTo(x + rad, y);
  ctx.arcTo(x + w, y, x + w, y + h, rad);
  ctx.arcTo(x + w, y + h, x, y + h, rad);
  ctx.arcTo(x, y + h, x, y, rad);
  ctx.arcTo(x, y, x + w, y, rad);
  ctx.closePath();
}

function fillRoundRect(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number,
  fill: string | CanvasGradient,
  stroke?: string,
  lineWidth = 2
) {
  roundRectPath(ctx, x, y, w, h, r);
  ctx.fillStyle = fill;
  ctx.fill();
  if (stroke) {
    ctx.strokeStyle = stroke;
    ctx.lineWidth = lineWidth;
    ctx.stroke();
  }
}

function fitText(ctx: CanvasRenderingContext2D, text: string, maxWidth: number): string {
  if (ctx.measureText(text).width <= maxWidth) return text;
  let s = text;
  while (s.length > 1 && ctx.measureText(s + '…').width > maxWidth) {
    s = s.slice(0, -1);
  }
  return s + '…';
}

function drawPill(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  label: string,
  font: string,
  bg: string,
  fg: string,
  border: string,
  padX = 14,
  height = 30,
  radius = 999
): number {
  ctx.font = font;
  const tw = ctx.measureText(label).width;
  const w = Math.ceil(tw + padX * 2);
  fillRoundRect(ctx, x, y, w, height, Math.min(radius, height / 2), bg, border, 1.8);
  ctx.fillStyle = fg;
  ctx.textBaseline = 'middle';
  ctx.textAlign = 'left';
  ctx.fillText(label, x + padX, y + height / 2 + 0.5);
  return w;
}

export async function generateSummaryPng(
  filteredCuotas: Cuota[],
  filter: GlobalFilter,
  currentUser: UserProfile | null
): Promise<SummaryImageResult> {
  const activeOnly = filteredCuotas.filter((q) => !isLockedStatus(q.estado));
  const items = activeOnly.length > 0 ? activeOnly : filteredCuotas;

  const sortedItems = [...items].sort((a, b) => {
    const d = b.fechaVencimiento.localeCompare(a.fechaVencimiento);
    if (d !== 0) return d;
    return a.nombreTransaccion.localeCompare(b.nombreTransaccion, 'es');
  });

  const total = sortedItems.reduce((acc, q) => acc + q.monto, 0);

  let pagado = 0;
  let abonado = 0;
  let pendiente = 0;
  let atrasado = 0;
  let futura = 0;

  for (const q of sortedItems) {
    const st = q.estado.trim().toUpperCase();
    if (st === 'PAGADO') pagado += q.monto;
    else if (st === 'ABONADO' || st === 'ABONO') abonado += q.monto;
    else if (st === 'PENDIENTE') pendiente += q.monto;
    else if (st === 'ATRASADO') atrasado += q.monto;
    else if (st === 'FUTURA') futura += q.monto;
  }

  const paidCombined = pagado + abonado;
  const avancePct = total > 0 ? Math.min(100, Math.round((paidCombined / total) * 100)) : 0;

  // Group by Banco
  const bancoMap = new Map<string, number>();
  for (const q of sortedItems) {
    const k = q.banco.trim() || 'Sin asignar';
    bancoMap.set(k, (bancoMap.get(k) || 0) + q.monto);
  }
  const bancoList = Array.from(bancoMap.entries()).sort((a, b) => b[1] - a[1]);

  // Group by Type / Category (+ Subcategory)
  const typeMap = new Map<string, number>();
  for (const q of sortedItems) {
    const k = itemTypeLabel(q);
    typeMap.set(k, (typeMap.get(k) || 0) + q.monto);
  }
  const rawTypes = Array.from(typeMap.entries()).sort((a, b) => b[1] - a[1]);
  const typeList: Array<[string, number]> =
    rawTypes.length <= 8
      ? rawTypes
      : [
          ...rawTypes.slice(0, 7),
          ['Otros', rawTypes.slice(7).reduce((acc, [, v]) => acc + v, 0)],
        ];

  // Group by Estado
  const estadoMap = new Map<string, number>();
  for (const q of sortedItems) {
    const st = q.estado.trim().toUpperCase() || 'OTRO';
    estadoMap.set(st, (estadoMap.get(st) || 0) + q.monto);
  }
  const estadoList = Array.from(estadoMap.entries()).sort((a, b) => b[1] - a[1]);

  const personaTitle = resolvePersonaTitle(sortedItems, filter, currentUser);
  const periodLabel = resolvePeriodLabel(sortedItems, filter);
  const bankLabel = resolveBankLabel(sortedItems, filter);

  const MAX_ROWS = 60;
  const visibleItems = sortedItems.slice(0, MAX_ROWS);
  const hiddenItems = sortedItems.slice(MAX_ROWS);
  const hiddenSubtotal = hiddenItems.reduce((acc, q) => acc + q.monto, 0);

  // Layout geometry (1080px width — crisp for WhatsApp)
  const W = 1080;
  const PAD = 40;
  const INNER_W = W - PAD * 2;
  const HERO_H = 294;
  const KPI_H = 128;

  const leftBankRows = Math.min(bancoList.length, 6);
  const leftNeeded = 64 + leftBankRows * 52 + 28 + 56 + 34 + estadoList.length * 40 + 20;
  const rightNeeded = 64 + Math.max(1, typeList.length) * 48 + 24;
  const CHARTS_H = Math.max(380, leftNeeded, rightNeeded);

  const TABLE_HEADER_H = 98;
  const ROW_H = 82;
  const EXTRA_OVERFLOW_H = hiddenItems.length > 0 ? 64 : 0;
  const TABLE_H =
    TABLE_HEADER_H + Math.max(1, visibleItems.length) * ROW_H + EXTRA_OVERFLOW_H + 16;
  const FOOTER_H = 148;

  const H = PAD + HERO_H + 24 + KPI_H + 24 + CHARTS_H + 24 + TABLE_H + 24 + FOOTER_H + PAD;

  const canvas = document.createElement('canvas');
  canvas.width = W;
  canvas.height = H;
  const ctx = canvas.getContext('2d');
  if (!ctx) {
    throw new Error('No se pudo inicializar el lienzo Canvas 2D.');
  }

  // Page background
  ctx.fillStyle = '#F8FAFC';
  ctx.fillRect(0, 0, W, H);

  let y = PAD;

  // =========================================================================
  // 1. HERO HEADER
  // =========================================================================
  const heroGrad = ctx.createLinearGradient(PAD, y, W - PAD, y + HERO_H);
  heroGrad.addColorStop(0, '#0F172A');
  heroGrad.addColorStop(0.5, '#1E3A5F');
  heroGrad.addColorStop(1, '#0284C7');
  fillRoundRect(ctx, PAD, y, INNER_W, HERO_H, 32, heroGrad);

  ctx.textBaseline = 'top';
  ctx.textAlign = 'left';
  ctx.font = `700 18px ${FONT_STACK}`;
  ctx.fillStyle = '#BAE6FD';
  ctx.fillText('SEGUIMIENTO TC  •  RESUMEN DE CUENTA', PAD + 34, y + 28);

  ctx.textAlign = 'right';
  ctx.font = `600 17px ${FONT_STACK}`;
  ctx.fillStyle = '#E0F2FE';
  ctx.fillText(`Emitido: ${formatTodayCl()}`, W - PAD - 34, y + 28);

  // Persona Name (left) & Total (right)
  ctx.textAlign = 'right';
  ctx.font = `700 16px ${FONT_STACK}`;
  ctx.fillStyle = '#BAE6FD';
  ctx.fillText('TOTAL PERÍODO', W - PAD - 34, y + 66);

  ctx.font = `800 46px ${FONT_STACK}`;
  ctx.fillStyle = '#FFFFFF';
  const totalStr = formatClp(total);
  const totalW = ctx.measureText(totalStr).width;
  ctx.fillText(totalStr, W - PAD - 34, y + 88);

  ctx.textAlign = 'left';
  ctx.font = `800 44px ${FONT_STACK}`;
  ctx.fillStyle = '#FFFFFF';
  const maxPersonaW = INNER_W - 68 - totalW - 24;
  ctx.fillText(fitText(ctx, personaTitle, Math.max(220, maxPersonaW)), PAD + 34, y + 70);

  // Filter chips
  const chips: string[] = [
    `Período: ${periodLabel}`,
    `Tarjeta: ${bankLabel}`,
    `${sortedItems.length} movimiento${sortedItems.length === 1 ? '' : 's'}`,
  ];
  let chipX = PAD + 34;
  const chipY = y + 144;
  for (const ch of chips) {
    ctx.font = `600 16px ${FONT_STACK}`;
    const trimmed = fitText(ctx, ch, 340);
    const w = drawPill(
      ctx,
      chipX,
      chipY,
      trimmed,
      `600 16px ${FONT_STACK}`,
      '#1E4D7B',
      '#FFFFFF',
      '#38BDF8',
      15,
      34,
      999
    );
    chipX += w + 10;
    if (chipX > W - PAD - 120) break;
  }

  // Progress bar inside Hero
  const barY = y + 224;
  ctx.textBaseline = 'top';
  ctx.textAlign = 'left';
  ctx.font = `600 17px ${FONT_STACK}`;
  ctx.fillStyle = '#E0F2FE';
  ctx.fillText('Avance Pagado / Abonado', PAD + 34, barY - 26);

  ctx.textAlign = 'right';
  ctx.font = `700 17px ${FONT_STACK}`;
  ctx.fillStyle = '#FFFFFF';
  ctx.fillText(`${avancePct}%  (${formatClp(paidCombined)} de ${totalStr})`, W - PAD - 34, barY - 26);

  const barX0 = PAD + 34;
  const barW = INNER_W - 68;
  fillRoundRect(ctx, barX0, barY + 4, barW, 16, 8, '#1E4068');
  if (avancePct > 0) {
    fillRoundRect(ctx, barX0, barY + 4, Math.max(16, (barW * avancePct) / 100), 16, 8, '#34D399');
  }

  y += HERO_H + 24;

  // =========================================================================
  // 2. KPI CARDS BY STATUS
  // =========================================================================
  const kpiCards: Array<{ label: string; amount: number; style: StatusPaletteEntry }> = [
    { label: 'PAGADO', amount: pagado, style: STATUS_STYLE.PAGADO },
    { label: 'ABONADO', amount: abonado, style: STATUS_STYLE.ABONADO },
    { label: 'PENDIENTE', amount: pendiente, style: STATUS_STYLE.PENDIENTE },
    { label: 'ATRASADO', amount: atrasado, style: STATUS_STYLE.ATRASADO },
  ];
  if (futura > 0) {
    kpiCards.push({ label: 'FUTURAS', amount: futura, style: STATUS_STYLE.FUTURA });
  }

  const kGap = 14;
  const kCardW = (INNER_W - kGap * (kpiCards.length - 1)) / kpiCards.length;
  const kAmtSize = kpiCards.length >= 5 ? 24 : 28;

  kpiCards.forEach((k, idx) => {
    const cx = PAD + idx * (kCardW + kGap);
    fillRoundRect(ctx, cx, y, kCardW, KPI_H, 22, '#FFFFFF', '#E2E8F0', 2);
    drawPill(
      ctx,
      cx + 16,
      y + 18,
      k.label,
      `700 14px ${FONT_STACK}`,
      k.style.bg,
      k.style.fg,
      k.style.border,
      11,
      26,
      999
    );
    ctx.textBaseline = 'top';
    ctx.textAlign = 'left';
    ctx.font = `800 ${kAmtSize}px ${FONT_STACK}`;
    ctx.fillStyle = k.style.fg;
    ctx.fillText(fitText(ctx, formatClp(k.amount), kCardW - 32), cx + 16, y + 66);
  });

  y += KPI_H + 24;

  // =========================================================================
  // 3. CHARTS SECTION (2 COLUMNS)
  // =========================================================================
  const colGap = 20;
  const colW = (INNER_W - colGap) / 2;
  const lx0 = PAD;
  const rx0 = PAD + colW + colGap;

  // Left card: Uso por Tarjeta / Banco + Distribución por Estado
  fillRoundRect(ctx, lx0, y, colW, CHARTS_H, 24, '#FFFFFF', '#E2E8F0', 2);
  ctx.textBaseline = 'top';
  ctx.textAlign = 'left';
  ctx.font = `700 20px ${FONT_STACK}`;
  ctx.fillStyle = '#0F172A';
  ctx.fillText('Uso por Tarjeta / Banco', lx0 + 24, y + 22);

  let cy = y + 60;
  const visibleBancos = bancoList.slice(0, 6);
  visibleBancos.forEach(([bName, bAmt], idx) => {
    const pct = total > 0 ? (bAmt / total) * 100 : 0;
    const rt = `${formatClp(bAmt)} (${Math.round(pct)}%)`;
    ctx.font = `700 16px ${FONT_STACK}`;
    const rw = ctx.measureText(rt).width;

    ctx.textAlign = 'left';
    ctx.font = `600 16px ${FONT_STACK}`;
    ctx.fillStyle = '#334155';
    ctx.fillText(fitText(ctx, bName, colW - 48 - rw - 10), lx0 + 24, cy);

    ctx.textAlign = 'right';
    ctx.font = `700 16px ${FONT_STACK}`;
    ctx.fillStyle = '#0F172A';
    ctx.fillText(rt, lx0 + colW - 24, cy);

    const by = cy + 26;
    const fullBarW = colW - 48;
    fillRoundRect(ctx, lx0 + 24, by, fullBarW, 12, 6, '#F1F5F9');
    if (pct > 0) {
      fillRoundRect(
        ctx,
        lx0 + 24,
        by,
        Math.max(12, (fullBarW * pct) / 100),
        12,
        6,
        CHART_PALETTE[idx % CHART_PALETTE.length]
      );
    }
    cy += 52;
  });

  // Divider inside left card
  const divY = cy + 8;
  ctx.strokeStyle = '#E2E8F0';
  ctx.lineWidth = 2;
  ctx.beginPath();
  ctx.moveTo(lx0 + 24, divY);
  ctx.lineTo(lx0 + colW - 24, divY);
  ctx.stroke();

  // Distribución por Estado
  ctx.textAlign = 'left';
  ctx.font = `700 20px ${FONT_STACK}`;
  ctx.fillStyle = '#0F172A';
  ctx.fillText('Distribución por Estado', lx0 + 24, divY + 18);

  const sbY = divY + 54;
  const sbW = colW - 48;
  fillRoundRect(ctx, lx0 + 24, sbY, sbW, 16, 8, '#F1F5F9');
  let segX = lx0 + 24;
  for (const [stName, stAmt] of estadoList) {
    if (stAmt <= 0 || total <= 0) continue;
    const segW = Math.max(8, (sbW * stAmt) / total);
    const drawW = Math.min(segW, lx0 + 24 + sbW - segX);
    if (drawW > 0) {
      fillRoundRect(ctx, segX, sbY, drawW, 16, 5, getStatusPalette(stName).bar);
      segX += drawW + 2;
    }
  }

  let ey = sbY + 32;
  for (const [stName, stAmt] of estadoList) {
    const pct = total > 0 ? (stAmt / total) * 100 : 0;
    const stCol = getStatusPalette(stName).bar;
    ctx.fillStyle = stCol;
    ctx.beginPath();
    ctx.arc(lx0 + 30, ey + 10, 6, 0, Math.PI * 2);
    ctx.fill();

    const prettyName = stName.charAt(0) + stName.slice(1).toLowerCase();
    ctx.textAlign = 'left';
    ctx.font = `600 16px ${FONT_STACK}`;
    ctx.fillStyle = '#334155';
    ctx.fillText(prettyName, lx0 + 46, ey);

    ctx.textAlign = 'right';
    ctx.font = `700 16px ${FONT_STACK}`;
    ctx.fillStyle = '#0F172A';
    ctx.fillText(`${formatClp(stAmt)} (${Math.round(pct)}%)`, lx0 + colW - 24, ey);
    ey += 40;
  }

  // Right card: Uso por Tipo / Categoría
  fillRoundRect(ctx, rx0, y, colW, CHARTS_H, 24, '#FFFFFF', '#E2E8F0', 2);
  ctx.textAlign = 'left';
  ctx.font = `700 20px ${FONT_STACK}`;
  ctx.fillStyle = '#0F172A';
  ctx.fillText('Uso por Tipo / Categoría', rx0 + 24, y + 22);

  let ry = y + 60;
  typeList.forEach(([tName, tAmt], idx) => {
    const pct = total > 0 ? (tAmt / total) * 100 : 0;
    const rt = `${formatClp(tAmt)} (${Math.round(pct)}%)`;
    ctx.font = `700 15px ${FONT_STACK}`;
    const rw = ctx.measureText(rt).width;

    ctx.textAlign = 'left';
    ctx.font = `600 15px ${FONT_STACK}`;
    ctx.fillStyle = '#334155';
    ctx.fillText(fitText(ctx, tName, colW - 48 - rw - 10), rx0 + 24, ry);

    ctx.textAlign = 'right';
    ctx.font = `700 15px ${FONT_STACK}`;
    ctx.fillStyle = '#0F172A';
    ctx.fillText(rt, rx0 + colW - 24, ry);

    const by = ry + 24;
    const fullBarW = colW - 48;
    fillRoundRect(ctx, rx0 + 24, by, fullBarW, 10, 5, '#F1F5F9');
    if (pct > 0) {
      fillRoundRect(
        ctx,
        rx0 + 24,
        by,
        Math.max(10, (fullBarW * pct) / 100),
        10,
        5,
        CHART_PALETTE[idx % CHART_PALETTE.length]
      );
    }
    ry += 48;
  });

  y += CHARTS_H + 24;

  // =========================================================================
  // 4. DETAIL TABLE
  // =========================================================================
  fillRoundRect(ctx, PAD, y, INNER_W, TABLE_H, 24, '#FFFFFF', '#E2E8F0', 2);

  ctx.textBaseline = 'top';
  ctx.textAlign = 'left';
  ctx.font = `700 22px ${FONT_STACK}`;
  ctx.fillStyle = '#0F172A';
  ctx.fillText('Detalle de Movimientos Filtrados', PAD + 28, y + 22);

  ctx.textAlign = 'right';
  ctx.font = `600 16px ${FONT_STACK}`;
  ctx.fillStyle = '#64748B';
  ctx.fillText(
    `${sortedItems.length} cuota${sortedItems.length === 1 ? '' : 's'} incluida${sortedItems.length === 1 ? '' : 's'}`,
    W - PAD - 28,
    y + 27
  );

  // Column header band
  const thY = y + 62;
  ctx.fillStyle = '#F1F5F9';
  ctx.fillRect(PAD + 2, thY, INNER_W - 4, 36);

  const COL_DESC = PAD + 28;
  const COL_CUOTA = PAD + 550;
  const COL_ESTADO = PAD + 662;
  const COL_MONTO_R = W - PAD - 28;

  ctx.textBaseline = 'middle';
  ctx.textAlign = 'left';
  ctx.font = `700 14px ${FONT_STACK}`;
  ctx.fillStyle = '#475569';
  ctx.fillText('DESCRIPCIÓN / TIPO', COL_DESC, thY + 18);
  ctx.fillText('CUOTA', COL_CUOTA, thY + 18);
  ctx.fillText('ESTADO', COL_ESTADO, thY + 18);

  ctx.textAlign = 'right';
  ctx.fillText('MONTO', COL_MONTO_R, thY + 18);

  let rowY = thY + 36;
  if (visibleItems.length === 0) {
    ctx.textBaseline = 'middle';
    ctx.textAlign = 'center';
    ctx.font = `500 18px ${FONT_STACK}`;
    ctx.fillStyle = '#94A3B8';
    ctx.fillText('Sin movimientos para los filtros actuales', W / 2, rowY + ROW_H / 2);
    rowY += ROW_H;
  } else {
    visibleItems.forEach((q, idx) => {
      if (idx % 2 === 1) {
        ctx.fillStyle = '#FAFBFD';
        ctx.fillRect(PAD + 2, rowY, INNER_W - 4, ROW_H);
      }
      if (idx > 0) {
        ctx.strokeStyle = '#E2E8F0';
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(PAD + 24, rowY);
        ctx.lineTo(W - PAD - 24, rowY);
        ctx.stroke();
      }

      // Description + subtitle
      const maxDescW = COL_CUOTA - COL_DESC - 18;
      ctx.textBaseline = 'top';
      ctx.textAlign = 'left';
      ctx.font = `700 19px ${FONT_STACK}`;
      ctx.fillStyle = '#0F172A';
      ctx.fillText(fitText(ctx, q.nombreTransaccion || 'Sin descripción', maxDescW), COL_DESC, rowY + 16);

      ctx.font = `400 15px ${FONT_STACK}`;
      ctx.fillStyle = '#64748B';
      const subtitle = `${itemTypeLabel(q)}  •  ${q.banco || 'Sin banco'}`;
      ctx.fillText(fitText(ctx, subtitle, maxDescW), COL_DESC, rowY + 46);

      // Cuota pill
      const cuotaStr = `${q.numeroCuota}/${q.cuotasTotales}`;
      const isMulti = q.cuotasTotales > 1;
      drawPill(
        ctx,
        COL_CUOTA,
        rowY + 25,
        cuotaStr,
        `700 15px ${FONT_STACK}`,
        isMulti ? '#E0F2FE' : '#F1F5F9',
        isMulti ? '#0369A1' : '#475569',
        isMulti ? '#BAE6FD' : '#CBD5E1',
        12,
        30,
        10
      );

      // Estado pill
      const stKey = (q.estado || 'PENDIENTE').trim().toUpperCase();
      const stStyle = getStatusPalette(stKey);
      drawPill(
        ctx,
        COL_ESTADO,
        rowY + 25,
        fitText(ctx, stKey, 120),
        `700 13px ${FONT_STACK}`,
        stStyle.bg,
        stStyle.fg,
        stStyle.border,
        12,
        30,
        999
      );

      // Monto right-aligned
      ctx.textBaseline = 'middle';
      ctx.textAlign = 'right';
      ctx.font = `800 21px ${FONT_STACK}`;
      ctx.fillStyle = '#0F172A';
      ctx.fillText(formatClp(q.monto), COL_MONTO_R, rowY + ROW_H / 2);

      rowY += ROW_H;
    });
  }

  if (hiddenItems.length > 0) {
    ctx.strokeStyle = '#E2E8F0';
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(PAD + 24, rowY);
    ctx.lineTo(W - PAD - 24, rowY);
    ctx.stroke();

    ctx.textBaseline = 'middle';
    ctx.textAlign = 'left';
    ctx.font = `600 16px ${FONT_STACK}`;
    ctx.fillStyle = '#475569';
    ctx.fillText(
      `... y ${hiddenItems.length} cuota(s) adicional(es) incluidas en el Total General`,
      COL_DESC,
      rowY + 32
    );

    ctx.textAlign = 'right';
    ctx.font = `700 18px ${FONT_STACK}`;
    ctx.fillStyle = '#0F172A';
    ctx.fillText(formatClp(hiddenSubtotal), COL_MONTO_R, rowY + 32);
  }

  y += TABLE_H + 24;

  // =========================================================================
  // 5. TOTAL GENERAL FOOTER
  // =========================================================================
  const footGrad = ctx.createLinearGradient(PAD, y, W - PAD, y + FOOTER_H);
  footGrad.addColorStop(0, '#0F172A');
  footGrad.addColorStop(0.5, '#1E293B');
  footGrad.addColorStop(1, '#0F172A');
  fillRoundRect(ctx, PAD, y, INNER_W, FOOTER_H, 26, footGrad);

  ctx.textBaseline = 'top';
  ctx.textAlign = 'right';
  ctx.font = `800 48px ${FONT_STACK}`;
  ctx.fillStyle = '#38BDF8';
  const footTotalW = ctx.measureText(totalStr).width;
  ctx.fillText(totalStr, W - PAD - 34, y + 44);

  const maxFootLeftW = INNER_W - 68 - footTotalW - 24;
  ctx.textAlign = 'left';
  ctx.font = `700 20px ${FONT_STACK}`;
  ctx.fillStyle = '#94A3B8';
  ctx.fillText('TOTAL GENERAL', PAD + 34, y + 26);

  ctx.font = `600 18px ${FONT_STACK}`;
  ctx.fillStyle = '#E2E8F0';
  ctx.fillText(
    fitText(ctx, `${personaTitle}  •  ${periodLabel}  •  ${bankLabel}`, Math.max(240, maxFootLeftW)),
    PAD + 34,
    y + 58
  );

  ctx.font = `400 14px ${FONT_STACK}`;
  ctx.fillStyle = '#64748B';
  ctx.fillText('Resumen generado automáticamente desde Seguimiento TC', PAD + 34, y + 98);

  const dataUrl = canvas.toDataURL('image/png');
  const blob = await new Promise<Blob>((resolve, reject) => {
    canvas.toBlob((b) => {
      if (b) resolve(b);
      else reject(new Error('No se pudo exportar la imagen PNG.'));
    }, 'image/png');
  });

  const fileName = `Resumen_${sanitizeFileSlug(personaTitle)}_${sanitizeFileSlug(periodLabel)}.png`;
  const caption = `Resumen Seguimiento TC — ${personaTitle} (${periodLabel}) • Total: ${totalStr}`;

  return { blob, dataUrl, fileName, caption };
}
