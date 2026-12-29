import { useMemo, useState } from 'react';
import { Filter, RotateCcw, Search, X } from 'lucide-react';
import {
  computeCrossFilterOptions,
  formatMonthLabel,
  pruneFilterSelections,
} from '../finance';
import type { Cuota, GlobalFilter } from '../types';

interface Props {
  allCuotas: Cuota[];
  filter: GlobalFilter;
  defaultFilter: GlobalFilter;
  onFilterChange: (next: GlobalFilter) => void;
}

function toggleInList(list: string[], val: string): string[] {
  return list.includes(val) ? list.filter((x) => x !== val) : [...list, val];
}

export function FilterBar({ allCuotas, filter, defaultFilter, onFilterChange }: Props) {
  const [openModal, setOpenModal] = useState(false);

  const opts = useMemo(
    () => computeCrossFilterOptions(allCuotas, filter.anios, filter.periodos),
    [allCuotas, filter.anios, filter.periodos]
  );

  const activeAdvancedCount =
    filter.estados.length +
    filter.bancos.length +
    filter.personas.length +
    filter.categorias.length +
    filter.subCategorias.length +
    (filter.fechaCompraDesde || filter.fechaCompraHasta ? 1 : 0) +
    (filter.fechaVencDesde || filter.fechaVencHasta ? 1 : 0);

  const updateWithPrune = (next: GlobalFilter) => {
    onFilterChange(pruneFilterSelections(allCuotas, next));
  };

  return (
    <div className="space-y-2">
      {/* Búsqueda + botón filtros avanzados + restablecer */}
      <div className="flex items-center gap-2">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={filter.query}
            onChange={(e) => onFilterChange({ ...filter, query: e.target.value })}
            placeholder="Buscar comercio, banco, persona..."
            className="w-full pl-9 pr-8 py-2 text-xs bg-white rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-sky-500"
          />
          {filter.query && (
            <button
              onClick={() => onFilterChange({ ...filter, query: '' })}
              className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 cursor-pointer"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          )}
        </div>

        <button
          onClick={() => setOpenModal(true)}
          className={`px-3 py-2 rounded-xl border text-xs font-semibold inline-flex items-center gap-1.5 cursor-pointer ${
            activeAdvancedCount > 0
              ? 'bg-sky-50 border-sky-300 text-sky-700'
              : 'bg-white border-slate-200 text-slate-700 hover:bg-slate-50'
          }`}
        >
          <Filter className="w-3.5 h-3.5" />
          Filtros
          {activeAdvancedCount > 0 && (
            <span className="px-1.5 py-0.5 rounded-full bg-sky-600 text-white text-[10px]">
              {activeAdvancedCount}
            </span>
          )}
        </button>

        <button
          onClick={() => onFilterChange(defaultFilter)}
          title="Restablecer filtro año actual"
          className="p-2 rounded-xl bg-white border border-slate-200 text-slate-500 hover:text-sky-600 cursor-pointer"
        >
          <RotateCcw className="w-4 h-4" />
        </button>
      </div>

      {/* Chips rápidos de Años y Meses en cascada */}
      {opts.anios.length > 0 && (
        <div className="flex items-center gap-1.5 overflow-x-auto no-scrollbar pb-0.5">
          {opts.anios.map((y) => {
            const sel = filter.anios.includes(y);
            return (
              <button
                key={y}
                onClick={() =>
                  updateWithPrune({ ...filter, anios: toggleInList(filter.anios, y) })
                }
                className={`shrink-0 px-2.5 py-1 rounded-lg text-xs font-bold border transition cursor-pointer ${
                  sel
                    ? 'bg-slate-900 text-white border-slate-900'
                    : 'bg-white text-slate-600 border-slate-200 hover:border-slate-300'
                }`}
              >
                {y}
              </button>
            );
          })}

          {opts.periodos.length > 0 && <div className="w-px h-4 bg-slate-300 shrink-0 mx-1" />}

          {opts.periodos.map((p) => {
            const sel = filter.periodos.includes(p);
            return (
              <button
                key={p}
                onClick={() =>
                  updateWithPrune({ ...filter, periodos: toggleInList(filter.periodos, p) })
                }
                className={`shrink-0 px-2.5 py-1 rounded-lg text-xs font-semibold border transition cursor-pointer ${
                  sel
                    ? 'bg-sky-600 text-white border-sky-600'
                    : 'bg-white text-slate-600 border-slate-200 hover:border-sky-300'
                }`}
              >
                {formatMonthLabel(p)}
              </button>
            );
          })}
        </div>
      )}

      {/* Modal de filtros cruzados completos */}
      {openModal && (
        <div className="fixed inset-0 z-50 bg-slate-900/50 backdrop-blur-xs flex items-end sm:items-center justify-center p-0 sm:p-4">
          <div className="bg-white w-full sm:max-w-lg max-h-[85vh] rounded-t-3xl sm:rounded-3xl flex flex-col overflow-hidden shadow-2xl">
            <div className="px-5 py-4 border-b border-slate-100 flex items-center justify-between">
              <h3 className="font-bold text-slate-900">Filtros Cruzados</h3>
              <button
                onClick={() => setOpenModal(false)}
                className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="p-5 overflow-y-auto space-y-4 text-xs">
              <ChipGroup
                title="Estado"
                options={opts.estados}
                selected={filter.estados}
                onToggle={(v) =>
                  onFilterChange({ ...filter, estados: toggleInList(filter.estados, v) })
                }
              />
              <ChipGroup
                title="Banco / Tarjeta"
                options={opts.bancos}
                selected={filter.bancos}
                onToggle={(v) =>
                  onFilterChange({ ...filter, bancos: toggleInList(filter.bancos, v) })
                }
              />
              {opts.personas.length > 1 && (
                <ChipGroup
                  title="Persona"
                  options={opts.personas}
                  selected={filter.personas}
                  onToggle={(v) =>
                    onFilterChange({ ...filter, personas: toggleInList(filter.personas, v) })
                  }
                />
              )}
              <ChipGroup
                title="Categoría"
                options={opts.categorias}
                selected={filter.categorias}
                onToggle={(v) =>
                  onFilterChange({ ...filter, categorias: toggleInList(filter.categorias, v) })
                }
              />
              {opts.subCategorias.length > 0 && (
                <ChipGroup
                  title="Subcategoría"
                  options={opts.subCategorias}
                  selected={filter.subCategorias}
                  onToggle={(v) =>
                    onFilterChange({
                      ...filter,
                      subCategorias: toggleInList(filter.subCategorias, v),
                    })
                  }
                />
              )}

              <div className="grid grid-cols-2 gap-2 pt-1">
                <div>
                  <label className="block font-semibold text-slate-600 mb-1">Vencimiento desde</label>
                  <input
                    type="date"
                    value={filter.fechaVencDesde}
                    onChange={(e) => onFilterChange({ ...filter, fechaVencDesde: e.target.value })}
                    className="w-full px-2.5 py-2 rounded-xl border border-slate-200"
                  />
                </div>
                <div>
                  <label className="block font-semibold text-slate-600 mb-1">Vencimiento hasta</label>
                  <input
                    type="date"
                    value={filter.fechaVencHasta}
                    onChange={(e) => onFilterChange({ ...filter, fechaVencHasta: e.target.value })}
                    className="w-full px-2.5 py-2 rounded-xl border border-slate-200"
                  />
                </div>
                <div>
                  <label className="block font-semibold text-slate-600 mb-1">Fecha compra desde</label>
                  <input
                    type="date"
                    value={filter.fechaCompraDesde}
                    onChange={(e) => onFilterChange({ ...filter, fechaCompraDesde: e.target.value })}
                    className="w-full px-2.5 py-2 rounded-xl border border-slate-200"
                  />
                </div>
                <div>
                  <label className="block font-semibold text-slate-600 mb-1">Fecha compra hasta</label>
                  <input
                    type="date"
                    value={filter.fechaCompraHasta}
                    onChange={(e) => onFilterChange({ ...filter, fechaCompraHasta: e.target.value })}
                    className="w-full px-2.5 py-2 rounded-xl border border-slate-200"
                  />
                </div>
              </div>
            </div>

            <div className="px-5 py-3.5 border-t border-slate-100 flex justify-between gap-2 bg-slate-50">
              <button
                onClick={() => onFilterChange(defaultFilter)}
                className="px-4 py-2 rounded-xl border border-slate-200 bg-white text-slate-600 text-xs font-semibold cursor-pointer"
              >
                Restablecer
              </button>
              <button
                onClick={() => setOpenModal(false)}
                className="px-5 py-2 rounded-xl bg-sky-600 text-white text-xs font-bold cursor-pointer"
              >
                Aplicar
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function ChipGroup({
  title,
  options,
  selected,
  onToggle,
}: {
  title: string;
  options: string[];
  selected: string[];
  onToggle: (val: string) => void;
}) {
  if (options.length === 0) return null;
  return (
    <div className="space-y-1.5">
      <div className="font-bold text-slate-700">{title}</div>
      <div className="flex flex-wrap gap-1.5">
        {options.map((o) => {
          const sel = selected.includes(o);
          return (
            <button
              key={o}
              type="button"
              onClick={() => onToggle(o)}
              className={`px-2.5 py-1 rounded-lg border text-xs font-medium transition cursor-pointer ${
                sel
                  ? 'bg-sky-600 text-white border-sky-600'
                  : 'bg-slate-50 text-slate-700 border-slate-200 hover:border-sky-300'
              }`}
            >
              {o}
            </button>
          );
        })}
      </div>
    </div>
  );
}
