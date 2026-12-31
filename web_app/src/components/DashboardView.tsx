import { useMemo, useState } from 'react';
import { Share2 } from 'lucide-react';
import {
  breakdownBy,
  computeKpis,
  formatClpDisplay,
  isAdminUser,
  statusColors,
} from '../finance';
import type { ApiMeta, BreakdownItem, Cuota, GlobalFilter, UserProfile } from '../types';
import { FilterBar } from './FilterBar';
import { ShareSummaryModal } from './ShareSummaryModal';

const PALETTE = ['#0284c7', '#059669', '#7c3aed', '#d97706', '#e11d48', '#0891b2', '#4f46e5'];

interface Props {
  allCuotas: Cuota[];
  filteredCuotas: Cuota[];
  filter: GlobalFilter;
  defaultFilter: GlobalFilter;
  meta: ApiMeta | null;
  lastSyncMillis: number;
  currentUser: UserProfile;
  effectiveReadOnly: boolean;
  hideAmounts: boolean;
  onFilterChange: (f: GlobalFilter) => void;
  onGoCuotas: () => void;
  onNotify: (msg: string) => void;
}

export function DashboardView({
  allCuotas,
  filteredCuotas,
  filter,
  defaultFilter,
  meta,
  lastSyncMillis,
  currentUser,
  effectiveReadOnly,
  hideAmounts,
  onFilterChange,
  onGoCuotas,
  onNotify,
}: Props) {
  const [showShareModal, setShowShareModal] = useState(false);
  const kpis = useMemo(() => computeKpis(filteredCuotas), [filteredCuotas]);
  const byBanco = useMemo(() => breakdownBy(filteredCuotas, (c) => c.banco), [filteredCuotas]);
  const byPersona = useMemo(() => breakdownBy(filteredCuotas, (c) => c.comprador), [filteredCuotas]);
  const byCategoria = useMemo(() => breakdownBy(filteredCuotas, (c) => c.categoria), [filteredCuotas]);
  const byEstado = useMemo(
    () => breakdownBy(filteredCuotas, (c) => c.estado, false),
    [filteredCuotas]
  );
  const recent = useMemo(
    () =>
      [...filteredCuotas]
        .sort((a, b) => b.fechaVencimiento.localeCompare(a.fechaVencimiento))
        .slice(0, 12),
    [filteredCuotas]
  );

  const paidPct =
    kpis.totalPeriodo > 0 ? Math.min(100, Math.round((kpis.pagado / kpis.totalPeriodo) * 100)) : 0;

  const syncText = lastSyncMillis
    ? new Date(lastSyncMillis).toLocaleString('es-CL', {
        day: '2-digit',
        month: '2-digit',
        hour: '2-digit',
        minute: '2-digit',
      })
    : 'Sin sincronizar';

  const isAdmin = isAdminUser(currentUser);
  const env = (meta?.env || '').toUpperCase();

  return (
    <div className="space-y-4 pb-24">
      {/* Banner de entorno */}
      <div className="bg-white rounded-2xl border border-slate-200 px-4 py-2.5 flex items-center justify-between gap-2">
        <div className="min-w-0">
          <div className="text-xs font-bold text-slate-800 truncate">
            {meta?.sheetName || 'Caché local'}
          </div>
          <div className="text-[11px] text-slate-500">
            Última sync: {syncText} •{' '}
            {!isAdmin
              ? `Vista ${currentUser.nombre} (Solo Consulta)`
              : effectiveReadOnly
                ? 'Escritura bloqueada'
                : 'Edición activa'}
          </div>
        </div>
        <span
          className={`shrink-0 text-[10px] font-bold px-2.5 py-1 rounded-full border ${
            !isAdmin
              ? 'bg-sky-50 text-sky-700 border-sky-200'
              : env === 'STAGING'
                ? 'bg-amber-50 text-amber-700 border-amber-200'
                : 'bg-emerald-50 text-emerald-700 border-emerald-200'
          }`}
        >
          {!isAdmin ? 'SOLO CONSULTA' : env === 'STAGING' ? 'ADMIN • STAGING' : 'ADMIN • PROD'}
        </span>
      </div>

      <FilterBar
        allCuotas={allCuotas}
        filter={filter}
        defaultFilter={defaultFilter}
        onFilterChange={onFilterChange}
      />

      {/* Hero Card */}
      <div className="rounded-3xl bg-gradient-to-br from-slate-900 via-[#1E3A5F] to-sky-600 p-5 text-white shadow-lg space-y-3">
        <div className="flex items-center justify-between gap-2">
          <span className="text-[11px] font-bold tracking-wider uppercase text-sky-200">
            Total Período
          </span>
          <div className="flex items-center gap-2">
            <span className="text-[11px] font-bold px-2.5 py-0.5 rounded-full bg-white/15 border border-white/25">
              {kpis.transacciones} cuotas
            </span>
            <button
              onClick={() => setShowShareModal(true)}
              disabled={filteredCuotas.length === 0}
              title="Generar imagen del resumen filtrado para WhatsApp"
              className="inline-flex items-center gap-1.5 text-[11px] font-bold px-3 py-1 rounded-full bg-emerald-500 hover:bg-emerald-400 disabled:opacity-40 text-white shadow-sm transition cursor-pointer"
            >
              <Share2 className="w-3.5 h-3.5" /> Compartir WhatsApp
            </button>
          </div>
        </div>
        <div className="text-3xl sm:text-4xl font-extrabold tracking-tight">
          {formatClpDisplay(kpis.totalPeriodo, hideAmounts)}
        </div>
        <div className="space-y-1">
          <div className="flex justify-between text-[11px] text-sky-100">
            <span>Avance pagado / abonado</span>
            <span className="font-bold text-white">{paidPct}%</span>
          </div>
          <div className="w-full h-2 rounded-full bg-white/20 overflow-hidden">
            <div
              className="h-full rounded-full bg-emerald-400 transition-all"
              style={{ width: `${paidPct}%` }}
            />
          </div>
        </div>
      </div>

      {/* 4 KPIs semánticos */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
        <KpiCard
          title="Pagado / Abonado"
          amount={formatClpDisplay(kpis.pagado, hideAmounts)}
          badgeClass="bg-emerald-50 text-emerald-700 border-emerald-200"
          valueClass="text-emerald-700"
        />
        <KpiCard
          title="Pendiente"
          amount={formatClpDisplay(kpis.pendiente, hideAmounts)}
          badgeClass="bg-amber-50 text-amber-700 border-amber-200"
          valueClass="text-amber-700"
        />
        <KpiCard
          title="Atrasado"
          amount={formatClpDisplay(kpis.atrasado, hideAmounts)}
          badgeClass="bg-rose-50 text-rose-700 border-rose-200"
          valueClass="text-rose-700"
        />
        <KpiCard
          title="Futuras"
          amount={formatClpDisplay(kpis.futuras, hideAmounts)}
          badgeClass="bg-violet-50 text-violet-700 border-violet-200"
          valueClass="text-violet-700"
        />
      </div>

      {/* Desgloses */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
        {byBanco.length > 0 && (
          <BreakdownCard title="Gasto por Banco / Tarjeta" items={byBanco} hideAmounts={hideAmounts} />
        )}
        {byPersona.length > 0 && (
          <BreakdownCard title="Gasto por Persona" items={byPersona} hideAmounts={hideAmounts} />
        )}
        {byCategoria.length > 0 && (
          <BreakdownCard
            title="Gasto por Categoría"
            items={byCategoria.slice(0, 8)}
            hideAmounts={hideAmounts}
          />
        )}
        {byEstado.length > 0 && (
          <BreakdownCard
            title="Distribución por Estado"
            items={byEstado}
            hideAmounts={hideAmounts}
            colorResolver={(label) => statusColors(label).bar}
          />
        )}
      </div>

      {/* Últimas cuotas */}
      <div className="space-y-2.5">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-bold text-slate-900">
            Últimas Cuotas ({filteredCuotas.length})
          </h3>
          <button
            onClick={onGoCuotas}
            className="text-xs font-semibold text-sky-700 bg-sky-50 px-3 py-1 rounded-lg hover:bg-sky-100 cursor-pointer"
          >
            Ver todas
          </button>
        </div>

        <div className="space-y-2">
          {recent.map((q) => {
            const st = statusColors(q.estado);
            return (
              <div
                key={q.idCuota}
                className="bg-white rounded-2xl border border-slate-200 px-3.5 py-3 flex items-center justify-between gap-3"
              >
                <div className="min-w-0">
                  <div className="text-xs font-bold text-slate-900 truncate">
                    {q.nombreTransaccion}
                  </div>
                  <div className="text-[11px] text-slate-500 truncate">
                    {q.fechaVencimiento} • {q.banco} • {q.comprador} • Cuota {q.numeroCuota}/
                    {q.cuotasTotales}
                  </div>
                </div>
                <div className="text-right shrink-0 space-y-1">
                  <div className={`text-xs font-extrabold ${st.text}`}>
                    {formatClpDisplay(q.monto, hideAmounts)}
                  </div>
                  <span
                    className={`inline-block text-[10px] font-bold px-2 py-0.5 rounded-full border ${st.bg} ${st.text} ${st.border}`}
                  >
                    {q.estado}
                  </span>
                </div>
              </div>
            );
          })}
        </div>
      </div>
      {showShareModal && (
        <ShareSummaryModal
          filteredCuotas={filteredCuotas}
          filter={filter}
          currentUser={currentUser}
          onClose={() => setShowShareModal(false)}
          onNotify={onNotify}
        />
      )}
    </div>
  );
}

function KpiCard({
  title,
  amount,
  badgeClass,
  valueClass,
}: {
  title: string;
  amount: string;
  badgeClass: string;
  valueClass: string;
}) {
  return (
    <div className="bg-white rounded-2xl border border-slate-200 p-3.5 space-y-2">
      <span
        className={`inline-block text-[10px] font-bold px-2 py-0.5 rounded-full border ${badgeClass}`}
      >
        {title}
      </span>
      <div className={`text-lg font-extrabold truncate ${valueClass}`}>{amount}</div>
    </div>
  );
}

function BreakdownCard({
  title,
  items,
  hideAmounts,
  colorResolver,
}: {
  title: string;
  items: BreakdownItem[];
  hideAmounts: boolean;
  colorResolver?: (label: string, idx: number) => string;
}) {
  return (
    <div className="bg-white rounded-2xl border border-slate-200 p-4 space-y-2.5">
      <h3 className="text-xs font-bold text-slate-900">{title}</h3>
      <div className="space-y-2">
        {items.map((item, idx) => {
          const color = colorResolver ? colorResolver(item.label, idx) : PALETTE[idx % PALETTE.length];
          return (
            <div key={item.label} className="space-y-1">
              <div className="flex justify-between text-xs gap-2">
                <span className="font-medium text-slate-700 truncate">{item.label}</span>
                <span className="font-semibold text-slate-600 shrink-0">
                  {formatClpDisplay(item.amount, hideAmounts)} ({Math.round(item.percentage)}%)
                </span>
              </div>
              <div className="w-full h-1.5 rounded-full bg-slate-100 overflow-hidden">
                <div
                  className="h-full rounded-full"
                  style={{ width: `${Math.min(100, item.percentage)}%`, backgroundColor: color }}
                />
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
