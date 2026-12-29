import { useMemo, useState } from 'react';
import { Lock, Pencil, Trash2 } from 'lucide-react';
import { formatClpDisplay, isLockedStatus, statusColors } from '../finance';
import type { Cuota, DiccionarioItem, GlobalFilter, UpdateCuotaPayload } from '../types';
import { FilterBar } from './FilterBar';

interface Props {
  allCuotas: Cuota[];
  filteredCuotas: Cuota[];
  diccionarios: DiccionarioItem[];
  filter: GlobalFilter;
  defaultFilter: GlobalFilter;
  effectiveReadOnly: boolean;
  hideAmounts: boolean;
  isBusy: boolean;
  onFilterChange: (f: GlobalFilter) => void;
  onChangeStatus: (cuotaId: string, newStatus: string) => void;
  onUpdateCuota: (cuotaId: string, payload: UpdateCuotaPayload) => void;
  onDeleteCuota: (cuotaId: string) => void;
}

export function CuotasView({
  allCuotas,
  filteredCuotas,
  diccionarios,
  filter,
  defaultFilter,
  effectiveReadOnly,
  hideAmounts,
  isBusy,
  onFilterChange,
  onChangeStatus,
  onUpdateCuota,
  onDeleteCuota,
}: Props) {
  const [quickStatus, setQuickStatus] = useState('TODOS');
  const [editing, setEditing] = useState<Cuota | null>(null);
  const [deleting, setDeleting] = useState<Cuota | null>(null);

  const availableStates = useMemo(() => {
    const fromDict = Array.from(
      new Set(
        diccionarios
          .filter((d) => d.tipo.toLowerCase() === 'estado' && d.habilitado.toLowerCase() === 'si')
          .map((d) => d.valor.trim().toUpperCase())
      )
    );
    return fromDict.length > 0
      ? fromDict
      : ['PENDIENTE', 'PAGADO', 'ABONADO', 'ATRASADO', 'FUTURA', 'CANCELADO'];
  }, [diccionarios]);

  const displayed = useMemo(() => {
    const base =
      quickStatus === 'TODOS'
        ? filteredCuotas
        : filteredCuotas.filter((q) => q.estado.toUpperCase() === quickStatus);
    return [...base].sort((a, b) => b.fechaVencimiento.localeCompare(a.fechaVencimiento));
  }, [filteredCuotas, quickStatus]);

  const activeSum = useMemo(
    () => displayed.filter((q) => !isLockedStatus(q.estado)).reduce((acc, q) => acc + q.monto, 0),
    [displayed]
  );

  const canEdit = !effectiveReadOnly && !isBusy;

  return (
    <div className="space-y-3 pb-24">
      <FilterBar
        allCuotas={allCuotas}
        filter={filter}
        defaultFilter={defaultFilter}
        onFilterChange={onFilterChange}
      />

      <div className="flex items-center gap-1.5 overflow-x-auto no-scrollbar pb-0.5">
        {['TODOS', ...availableStates].map((st) => {
          const sel = quickStatus === st;
          return (
            <button
              key={st}
              onClick={() => setQuickStatus(st)}
              className={`shrink-0 px-2.5 py-1 rounded-lg text-[11px] font-bold border transition cursor-pointer ${
                sel
                  ? 'bg-sky-600 text-white border-sky-600'
                  : 'bg-white text-slate-600 border-slate-200 hover:border-sky-300'
              }`}
            >
              {st}
            </button>
          );
        })}
      </div>

      <div className="flex items-center justify-between text-xs px-1">
        <span className="font-semibold text-slate-500">{displayed.length} cuotas encontradas</span>
        <span className="font-bold text-slate-900">
          Suma: {formatClpDisplay(activeSum, hideAmounts)}
        </span>
      </div>

      <div className="space-y-2.5">
        {displayed.slice(0, 250).map((q) => {
          const st = statusColors(q.estado);
          const locked = isLockedStatus(q.estado);
          const stateOpts = availableStates.includes(q.estado)
            ? availableStates
            : [q.estado, ...availableStates];

          return (
            <div
              key={q.idCuota}
              className="bg-white rounded-2xl border border-slate-200 p-3.5 space-y-2.5"
            >
              <div className="flex items-start justify-between gap-3">
                <div className="min-w-0">
                  <div className="text-sm font-bold text-slate-900 truncate">
                    {q.nombreTransaccion}
                  </div>
                  <div className="text-[11px] text-slate-500 truncate">
                    {q.banco} • {q.comprador} • {q.categoria}
                  </div>
                </div>
                <div className="text-right shrink-0">
                  <div className={`text-sm font-extrabold ${st.text}`}>
                    {formatClpDisplay(q.monto, hideAmounts)}
                  </div>
                  <div className="text-[10px] text-slate-400">
                    Cuota {q.numeroCuota}/{q.cuotasTotales}
                  </div>
                </div>
              </div>

              <div className="flex items-center justify-between gap-2 pt-1 border-t border-slate-100">
                <div className="text-[11px] text-slate-500">
                  <div>Vence: {q.fechaVencimiento}</div>
                  {q.fechaPago && (
                    <div className="text-emerald-700 font-medium">Pagado: {q.fechaPago}</div>
                  )}
                </div>

                <div className="flex items-center gap-1.5">
                  {canEdit && !locked ? (
                    <select
                      value={q.estado}
                      onChange={(e) => onChangeStatus(q.idCuota, e.target.value)}
                      className={`text-[11px] font-bold px-2.5 py-1 rounded-xl border cursor-pointer ${st.bg} ${st.text} ${st.border}`}
                    >
                      {stateOpts.map((opt) => (
                        <option key={opt} value={opt}>
                          {opt}
                        </option>
                      ))}
                    </select>
                  ) : (
                    <span
                      className={`inline-flex items-center gap-1 text-[11px] font-bold px-2.5 py-1 rounded-xl border ${st.bg} ${st.text} ${st.border}`}
                    >
                      {locked && <Lock className="w-3 h-3" />}
                      {q.estado}
                    </span>
                  )}

                  {canEdit && (
                    <>
                      <button
                        onClick={() => setEditing(q)}
                        title="Editar cuota"
                        className="p-1.5 rounded-lg text-sky-600 hover:bg-sky-50 cursor-pointer"
                      >
                        <Pencil className="w-4 h-4" />
                      </button>
                      <button
                        onClick={() => setDeleting(q)}
                        title="Eliminar cuota"
                        className="p-1.5 rounded-lg text-rose-600 hover:bg-rose-50 cursor-pointer"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </>
                  )}
                </div>
              </div>
            </div>
          );
        })}

        {displayed.length > 250 && (
          <p className="text-center text-xs text-slate-400 py-2">
            Mostrando las primeras 250 cuotas. Usa los filtros para acotar tu búsqueda.
          </p>
        )}
      </div>

      {editing && (
        <EditCuotaModal
          cuota={editing}
          availableStates={availableStates}
          onClose={() => setEditing(null)}
          onSave={(payload) => {
            const id = editing.idCuota;
            setEditing(null);
            onUpdateCuota(id, payload);
          }}
        />
      )}

      {deleting && (
        <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-sm w-full p-5 space-y-4 shadow-2xl">
            <h3 className="font-bold text-rose-700 text-base">Eliminar Cuota</h3>
            <p className="text-xs text-slate-600">
              ¿Seguro que deseas eliminar la cuota {deleting.numeroCuota}/{deleting.cuotasTotales} de{' '}
              <strong>{deleting.nombreTransaccion}</strong> (
              {formatClpDisplay(deleting.monto, hideAmounts)}, vence {deleting.fechaVencimiento})?
            </p>
            <div className="flex justify-end gap-2">
              <button
                onClick={() => setDeleting(null)}
                className="px-4 py-2 rounded-xl text-xs font-semibold text-slate-600 hover:bg-slate-100 cursor-pointer"
              >
                Cancelar
              </button>
              <button
                onClick={() => {
                  const id = deleting.idCuota;
                  setDeleting(null);
                  onDeleteCuota(id);
                }}
                className="px-4 py-2 rounded-xl bg-rose-600 text-white text-xs font-bold cursor-pointer"
              >
                Eliminar
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function EditCuotaModal({
  cuota,
  availableStates,
  onClose,
  onSave,
}: {
  cuota: Cuota;
  availableStates: string[];
  onClose: () => void;
  onSave: (p: UpdateCuotaPayload) => void;
}) {
  const [fecha, setFecha] = useState(cuota.fechaVencimiento);
  const [monto, setMonto] = useState(String(Math.round(cuota.monto)));
  const [estado, setEstado] = useState(cuota.estado);

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4">
      <div className="bg-white rounded-3xl max-w-sm w-full p-5 space-y-3.5 shadow-2xl">
        <h3 className="font-bold text-slate-900">Editar Cuota</h3>
        <div className="space-y-2.5 text-xs">
          <div>
            <label className="block font-semibold text-slate-600 mb-1">Fecha Vencimiento</label>
            <input
              type="date"
              value={fecha}
              onChange={(e) => setFecha(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200"
            />
          </div>
          <div>
            <label className="block font-semibold text-slate-600 mb-1">Monto (CLP)</label>
            <input
              type="number"
              value={monto}
              onChange={(e) => setMonto(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200"
            />
          </div>
          <div>
            <label className="block font-semibold text-slate-600 mb-1">Estado</label>
            <select
              value={estado}
              onChange={(e) => setEstado(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200"
            >
              {availableStates.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </select>
          </div>
        </div>
        <div className="flex justify-end gap-2 pt-2">
          <button
            onClick={onClose}
            className="px-4 py-2 rounded-xl text-xs font-semibold text-slate-600 hover:bg-slate-100 cursor-pointer"
          >
            Cancelar
          </button>
          <button
            onClick={() => onSave({ fechaVencimiento: fecha, monto: Number(monto) || 0, estado })}
            className="px-4 py-2 rounded-xl bg-sky-600 text-white text-xs font-bold cursor-pointer"
          >
            Guardar
          </button>
        </div>
      </div>
    </div>
  );
}
