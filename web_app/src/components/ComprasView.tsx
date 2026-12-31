import { useMemo, useState } from 'react';
import { FileSpreadsheet, Loader2, Pencil, Plus, Trash2, Users, X } from 'lucide-react';
import {
  formatClp,
  formatClpDisplay,
  normalizeId,
  previewInstallments,
  resolveDictionaryId,
} from '../finance';
import type {
  Compra,
  CreateCompraPayload,
  Cuota,
  DiccionarioItem,
  GlobalFilter,
  UpdateCompraPayload,
} from '../types';
import { FilterBar } from './FilterBar';

interface Props {
  compras: Compra[];
  allCuotas: Cuota[];
  diccionarios: DiccionarioItem[];
  filter: GlobalFilter;
  defaultFilter: GlobalFilter;
  effectiveReadOnly: boolean;
  hideAmounts: boolean;
  isBusy: boolean;
  onFilterChange: (f: GlobalFilter) => void;
  onCreateCompra: (payload: CreateCompraPayload) => void;
  onCreateSplitCompra: (items: CreateCompraPayload[]) => void;
  onUpdateCompra: (compraId: string, payload: UpdateCompraPayload) => void;
  onDeleteCompra: (compraId: string) => void;
  onImportarMasivo: () => Promise<{ status: string; procesados: number; message: string } | null>;
}

export function ComprasView({
  compras,
  allCuotas,
  diccionarios,
  filter,
  defaultFilter,
  effectiveReadOnly,
  hideAmounts,
  isBusy,
  onFilterChange,
  onCreateCompra,
  onCreateSplitCompra,
  onUpdateCompra,
  onDeleteCompra,
  onImportarMasivo,
}: Props) {
  const [showNew, setShowNew] = useState(false);
  const [showBulkImport, setShowBulkImport] = useState(false);
  const [bulkResult, setBulkResult] = useState<{ status: string; procesados: number; message: string } | null>(null);
  const [editing, setEditing] = useState<Compra | null>(null);
  const [deleting, setDeleting] = useState<Compra | null>(null);

  const sorted = useMemo(
    () => [...compras].sort((a, b) => b.fecha.localeCompare(a.fecha)),
    [compras]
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

      <div className="flex items-center justify-between gap-2 px-1 flex-wrap">
        <span className="text-xs font-semibold text-slate-500">
          {sorted.length} compras en el filtro
        </span>
        {canEdit ? (
          <div className="flex items-center gap-2">
            <button
              onClick={() => {
                setBulkResult(null);
                setShowBulkImport(true);
              }}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl bg-emerald-50 hover:bg-emerald-100 text-emerald-700 border border-emerald-200 text-xs font-bold shadow-sm cursor-pointer"
            >
              <FileSpreadsheet className="w-4 h-4" /> Importar Masivo
            </button>
            <button
              onClick={() => setShowNew(true)}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-sky-600 hover:bg-sky-700 text-white text-xs font-bold shadow-sm cursor-pointer"
            >
              <Plus className="w-4 h-4" /> Nueva Compra
            </button>
          </div>
        ) : (
          <span className="text-[10px] font-bold px-2.5 py-1 rounded-full bg-sky-50 text-sky-700 border border-sky-200">
            SOLO CONSULTA
          </span>
        )}
      </div>

      <div className="space-y-2.5">
        {sorted.slice(0, 200).map((c) => (
          <div
            key={c.idCompra}
            className="bg-white rounded-2xl border border-slate-200 p-3.5 space-y-2"
          >
            <div className="flex items-start justify-between gap-3">
              <div className="min-w-0">
                <div className="text-sm font-bold text-slate-900 truncate">{c.nombre}</div>
                <div className="text-[11px] text-slate-500 truncate">
                  {c.fecha} • {c.banco} • {c.comprador}
                </div>
                <div className="text-[11px] text-slate-400 truncate">
                  {c.categoria}
                  {c.subCategoria ? ` • ${c.subCategoria}` : ''}
                </div>
              </div>
              <div className="text-right shrink-0">
                <div className="text-sm font-extrabold text-slate-900">
                  {formatClpDisplay(c.montoTotal, hideAmounts)}
                </div>
                <div className="text-[11px] font-semibold text-sky-700">
                  {c.cuotasTotales}x {formatClpDisplay(c.montoCuota, hideAmounts)}
                </div>
              </div>
            </div>

            {canEdit && (
              <div className="flex justify-end gap-1.5 pt-1 border-t border-slate-100">
                <button
                  onClick={() => setEditing(c)}
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold text-sky-700 hover:bg-sky-50 cursor-pointer"
                >
                  <Pencil className="w-3.5 h-3.5" /> Editar
                </button>
                <button
                  onClick={() => setDeleting(c)}
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold text-rose-600 hover:bg-rose-50 cursor-pointer"
                >
                  <Trash2 className="w-3.5 h-3.5" /> Eliminar
                </button>
              </div>
            )}
          </div>
        ))}
      </div>

      {showBulkImport && (
        <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-md w-full p-5 space-y-4 shadow-2xl text-xs">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <div className="w-8 h-8 rounded-xl bg-emerald-50 border border-emerald-200 flex items-center justify-center text-emerald-600">
                  <FileSpreadsheet className="w-4 h-4" />
                </div>
                <h3 className="font-bold text-slate-900 text-base">Importación Masiva (Excel)</h3>
              </div>
              <button
                onClick={() => !isBusy && setShowBulkImport(false)}
                disabled={isBusy}
                className="p-1 text-slate-400 hover:bg-slate-100 rounded-lg cursor-pointer"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <p className="text-slate-600 leading-relaxed">
              Pega tus compras masivas desde Excel en la pestaña{' '}
              <strong className="text-slate-900">Importador_Masivo</strong> de tu Google Sheets y
              luego presiona el botón de abajo. Si la pestaña no existe todavía, se creará
              automáticamente con las columnas listas.
            </p>

            {bulkResult && (
              <div
                className={`p-3 rounded-2xl border whitespace-pre-line font-semibold ${
                  bulkResult.status === 'ok'
                    ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
                    : 'bg-sky-50 border-sky-200 text-sky-800'
                }`}
              >
                {bulkResult.message}
              </div>
            )}

            <div className="flex justify-end gap-2 pt-1">
              <button
                onClick={() => setShowBulkImport(false)}
                disabled={isBusy}
                className="px-4 py-2 rounded-xl text-slate-600 font-semibold hover:bg-slate-100 cursor-pointer"
              >
                Cerrar
              </button>
              <button
                onClick={async () => {
                  const res = await onImportarMasivo();
                  if (res) setBulkResult(res);
                }}
                disabled={isBusy}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 disabled:opacity-50 text-white font-bold cursor-pointer"
              >
                {isBusy && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                {isBusy ? 'Importando...' : 'Preparar Hoja / Ejecutar Importación'}
              </button>
            </div>
          </div>
        </div>
      )}

      {showNew && (
        <NewCompraModal
          diccionarios={diccionarios}
          onClose={() => setShowNew(false)}
          onSubmitSingle={(p) => {
            setShowNew(false);
            onCreateCompra(p);
          }}
          onSubmitSplit={(items) => {
            setShowNew(false);
            onCreateSplitCompra(items);
          }}
        />
      )}

      {editing && (
        <EditCompraModal
          compra={editing}
          diccionarios={diccionarios}
          onClose={() => setEditing(null)}
          onSave={(payload) => {
            const id = editing.idCompra;
            setEditing(null);
            onUpdateCompra(id, payload);
          }}
        />
      )}

      {deleting && (
        <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-sm w-full p-5 space-y-4 shadow-2xl">
            <h3 className="font-bold text-rose-700 text-base">Eliminar Compra</h3>
            <p className="text-xs text-slate-600">
              Se eliminará <strong>{deleting.nombre}</strong> (
              {formatClpDisplay(deleting.montoTotal, hideAmounts)}) junto con sus{' '}
              {
                allCuotas.filter(
                  (q) => normalizeId(q.idCompra) === normalizeId(deleting.idCompra)
                ).length
              }{' '}
              cuota(s) asociadas en Google Sheets.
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
                  const id = deleting.idCompra;
                  setDeleting(null);
                  onDeleteCompra(id);
                }}
                className="px-4 py-2 rounded-xl bg-rose-600 text-white text-xs font-bold cursor-pointer"
              >
                Eliminar todo
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function getDictOptions(diccionarios: DiccionarioItem[], tipo: string): DiccionarioItem[] {
  return diccionarios
    .filter(
      (d) =>
        d.tipo.toLowerCase() === tipo.toLowerCase() &&
        d.habilitado.toLowerCase() === 'si'
    )
    .sort((a, b) => a.valor.localeCompare(b.valor, 'es'));
}

function NewCompraModal({
  diccionarios,
  onClose,
  onSubmitSingle,
  onSubmitSplit,
}: {
  diccionarios: DiccionarioItem[];
  onClose: () => void;
  onSubmitSingle: (p: CreateCompraPayload) => void;
  onSubmitSplit: (items: CreateCompraPayload[]) => void;
}) {
  const bancos = useMemo(() => getDictOptions(diccionarios, 'Banco'), [diccionarios]);
  const personas = useMemo(() => getDictOptions(diccionarios, 'Persona'), [diccionarios]);
  const categorias = useMemo(() => getDictOptions(diccionarios, 'Categoria'), [diccionarios]);
  const subCats = useMemo(() => getDictOptions(diccionarios, 'Sub Categoria Hogar'), [diccionarios]);

  const today = new Date().toISOString().slice(0, 10);
  const [nombre, setNombre] = useState('');
  const [fecha, setFecha] = useState(today);
  const [monto, setMonto] = useState('');
  const [cuotas, setCuotas] = useState('1');
  const [gracia, setGracia] = useState('0');
  const [bancoId, setBancoId] = useState(bancos[0]?.id || '');
  const [compradorId, setCompradorId] = useState(personas[0]?.id || '');
  const [categoriaId, setCategoriaId] = useState(categorias[0]?.id || '');
  const [subcategoriaId, setSubcategoriaId] = useState('');
  const [isSplit, setIsSplit] = useState(false);
  const [splitRows, setSplitRows] = useState<Array<{ personaId: string; monto: string }>>([
    { personaId: personas[0]?.id || '', monto: '' },
    { personaId: personas[1]?.id || personas[0]?.id || '', monto: '' },
  ]);
  const [error, setError] = useState<string | null>(null);

  const selectedCatName = categorias.find((c) => c.id === categoriaId)?.valor || '';
  const showSubCat = /hogar|cuenta/i.test(selectedCatName);

  const numMonto = Number(monto) || 0;
  const numCuotas = isSplit ? 1 : Math.max(1, Number(cuotas) || 1);
  const numGracia = Math.max(0, Number(gracia) || 0);

  const preview = useMemo(
    () => previewInstallments(fecha, numMonto, numCuotas, numGracia),
    [fecha, numMonto, numCuotas, numGracia]
  );

  const splitSum = splitRows.reduce((acc, r) => acc + (Number(r.monto) || 0), 0);

  const distributeEqually = () => {
    if (numMonto <= 0 || splitRows.length < 2) return;
    const base = Math.floor(numMonto / splitRows.length);
    const rem = Math.round(numMonto - base * splitRows.length);
    setSplitRows(
      splitRows.map((r, idx) => ({
        ...r,
        monto: String(idx === 0 ? base + rem : base),
      }))
    );
  };

  const handleSave = () => {
    if (!nombre.trim()) return setError('Ingresa el nombre de la compra.');
    if (numMonto <= 0) return setError('Ingresa un monto mayor a 0.');
    if (!fecha) return setError('Selecciona la fecha.');

    if (!isSplit) {
      onSubmitSingle({
        nombre: nombre.trim(),
        monto: numMonto,
        cuotas: numCuotas,
        gracia: numGracia,
        banco: bancoId,
        comprador: compradorId,
        categoria: categoriaId,
        subcategoria: showSubCat ? subcategoriaId : '',
        fecha,
      });
    } else {
      if (splitRows.length < 2) return setError('Agrega al menos 2 personas.');
      if (splitRows.some((r) => (Number(r.monto) || 0) <= 0)) {
        return setError('Cada persona debe tener un monto mayor a 0.');
      }
      if (Math.abs(splitSum - numMonto) > 1) {
        return setError(`La suma dividida (${formatClp(splitSum)}) debe igualar el total (${formatClp(numMonto)}).`);
      }
      const items: CreateCompraPayload[] = splitRows.map((r) => ({
        nombre: nombre.trim(),
        monto: Number(r.monto),
        cuotas: 1,
        gracia: numGracia,
        banco: bancoId,
        comprador: r.personaId,
        categoria: categoriaId,
        subcategoria: showSubCat ? subcategoriaId : '',
        fecha,
      }));
      onSubmitSplit(items);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-end sm:items-center justify-center p-0 sm:p-4">
      <div className="bg-white w-full sm:max-w-lg max-h-[90vh] rounded-t-3xl sm:rounded-3xl flex flex-col overflow-hidden shadow-2xl">
        <div className="px-5 py-4 border-b border-slate-100 flex items-center justify-between">
          <h3 className="font-bold text-slate-900">Nueva Compra</h3>
          <button onClick={onClose} className="p-1 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="p-5 overflow-y-auto space-y-3 text-xs">
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => setIsSplit(false)}
              className={`flex-1 py-2 rounded-xl font-bold border cursor-pointer ${
                !isSplit
                  ? 'bg-sky-600 text-white border-sky-600'
                  : 'bg-slate-50 text-slate-600 border-slate-200'
              }`}
            >
              Compra Normal
            </button>
            <button
              type="button"
              onClick={() => setIsSplit(true)}
              className={`flex-1 py-2 rounded-xl font-bold border inline-flex items-center justify-center gap-1.5 cursor-pointer ${
                isSplit
                  ? 'bg-sky-600 text-white border-sky-600'
                  : 'bg-slate-50 text-slate-600 border-slate-200'
              }`}
            >
              <Users className="w-3.5 h-3.5" /> Pago Dividido
            </button>
          </div>

          <input
            type="text"
            value={nombre}
            onChange={(e) => {
              setNombre(e.target.value);
              setError(null);
            }}
            placeholder="Descripción / Comercio"
            className="w-full px-3 py-2.5 rounded-xl border border-slate-200"
          />

          <div className="grid grid-cols-2 gap-2">
            <div>
              <label className="block font-semibold text-slate-600 mb-1">Fecha compra</label>
              <input
                type="date"
                value={fecha}
                onChange={(e) => setFecha(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200"
              />
            </div>
            <div>
              <label className="block font-semibold text-slate-600 mb-1">Monto Total (CLP)</label>
              <input
                type="number"
                value={monto}
                onChange={(e) => {
                  setMonto(e.target.value);
                  setError(null);
                }}
                placeholder="Ej: 45000"
                className="w-full px-3 py-2 rounded-xl border border-slate-200"
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-2">
            {!isSplit && (
              <div>
                <label className="block font-semibold text-slate-600 mb-1">Cuotas</label>
                <input
                  type="number"
                  min={1}
                  max={72}
                  value={cuotas}
                  onChange={(e) => setCuotas(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border border-slate-200"
                />
              </div>
            )}
            <div>
              <label className="block font-semibold text-slate-600 mb-1">Meses de gracia</label>
              <input
                type="number"
                min={0}
                max={12}
                value={gracia}
                onChange={(e) => setGracia(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200"
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-2">
            <div>
              <label className="block font-semibold text-slate-600 mb-1">Banco / Tarjeta</label>
              <select
                value={bancoId}
                onChange={(e) => setBancoId(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200"
              >
                {bancos.map((b) => (
                  <option key={b.id} value={b.id}>
                    {b.valor}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block font-semibold text-slate-600 mb-1">Categoría</label>
              <select
                value={categoriaId}
                onChange={(e) => setCategoriaId(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200"
              >
                {categorias.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.valor}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {showSubCat && subCats.length > 0 && (
            <div>
              <label className="block font-semibold text-slate-600 mb-1">Subcategoría Hogar</label>
              <select
                value={subcategoriaId}
                onChange={(e) => setSubcategoriaId(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200"
              >
                <option value="">(Ninguna)</option>
                {subCats.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.valor}
                  </option>
                ))}
              </select>
            </div>
          )}

          {!isSplit ? (
            <div>
              <label className="block font-semibold text-slate-600 mb-1">Comprador / Persona</label>
              <select
                value={compradorId}
                onChange={(e) => setCompradorId(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200"
              >
                {personas.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.valor}
                  </option>
                ))}
              </select>
            </div>
          ) : (
            <div className="space-y-2 p-3 rounded-2xl bg-slate-50 border border-slate-200">
              <div className="flex items-center justify-between">
                <span className="font-bold text-slate-700">Dividir entre personas (1 cuota)</span>
                <button
                  type="button"
                  onClick={distributeEqually}
                  className="text-sky-700 font-bold hover:underline cursor-pointer"
                >
                  Partes iguales
                </button>
              </div>
              {splitRows.map((row, idx) => (
                <div key={idx} className="flex gap-2 items-center">
                  <select
                    value={row.personaId}
                    onChange={(e) =>
                      setSplitRows(
                        splitRows.map((r, i) => (i === idx ? { ...r, personaId: e.target.value } : r))
                      )
                    }
                    className="flex-1 px-2.5 py-1.5 rounded-xl border border-slate-200 bg-white"
                  >
                    {personas.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.valor}
                      </option>
                    ))}
                  </select>
                  <input
                    type="number"
                    value={row.monto}
                    onChange={(e) =>
                      setSplitRows(
                        splitRows.map((r, i) => (i === idx ? { ...r, monto: e.target.value } : r))
                      )
                    }
                    placeholder="Monto"
                    className="w-28 px-2.5 py-1.5 rounded-xl border border-slate-200 bg-white"
                  />
                  {splitRows.length > 2 && (
                    <button
                      type="button"
                      onClick={() => setSplitRows(splitRows.filter((_, i) => i !== idx))}
                      className="text-rose-500 p-1 cursor-pointer"
                    >
                      <X className="w-4 h-4" />
                    </button>
                  )}
                </div>
              ))}
              <div className="flex items-center justify-between pt-1">
                {splitRows.length < 6 && (
                  <button
                    type="button"
                    onClick={() =>
                      setSplitRows([...splitRows, { personaId: personas[0]?.id || '', monto: '' }])
                    }
                    className="text-sky-700 font-semibold cursor-pointer"
                  >
                    + Agregar persona
                  </button>
                )}
                <span
                  className={`font-bold ${
                    Math.abs(splitSum - numMonto) <= 1 ? 'text-emerald-700' : 'text-rose-600'
                  }`}
                >
                  Suma: {formatClp(splitSum)} / {formatClp(numMonto)}
                </span>
              </div>
            </div>
          )}

          {!isSplit && preview.length > 0 && (
            <div className="p-3 rounded-2xl bg-sky-50 border border-sky-200 space-y-1">
              <div className="font-bold text-sky-900">
                Previsualización ({preview.length} cuota{preview.length > 1 ? 's' : ''})
              </div>
              <div className="text-[11px] text-sky-800 space-y-0.5 max-h-24 overflow-y-auto">
                {preview.slice(0, 6).map((p) => (
                  <div key={p.numeroCuota} className="flex justify-between">
                    <span>
                      Cuota {p.numeroCuota} ({p.fechaVencimiento})
                    </span>
                    <span className="font-bold">{formatClp(p.monto)}</span>
                  </div>
                ))}
                {preview.length > 6 && (
                  <div className="text-sky-600">... y {preview.length - 6} cuota(s) más.</div>
                )}
              </div>
            </div>
          )}

          {error && <p className="text-xs font-bold text-rose-600">{error}</p>}
        </div>

        <div className="px-5 py-3.5 border-t border-slate-100 flex justify-end gap-2 bg-slate-50">
          <button
            onClick={onClose}
            className="px-4 py-2 rounded-xl text-xs font-semibold text-slate-600 cursor-pointer"
          >
            Cancelar
          </button>
          <button
            onClick={handleSave}
            className="px-5 py-2 rounded-xl bg-sky-600 hover:bg-sky-700 text-white text-xs font-bold cursor-pointer"
          >
            Guardar Compra
          </button>
        </div>
      </div>
    </div>
  );
}

function EditCompraModal({
  compra,
  diccionarios,
  onClose,
  onSave,
}: {
  compra: Compra;
  diccionarios: DiccionarioItem[];
  onClose: () => void;
  onSave: (p: UpdateCompraPayload) => void;
}) {
  const bancos = useMemo(() => getDictOptions(diccionarios, 'Banco'), [diccionarios]);
  const personas = useMemo(() => getDictOptions(diccionarios, 'Persona'), [diccionarios]);
  const categorias = useMemo(() => getDictOptions(diccionarios, 'Categoria'), [diccionarios]);
  const subCats = useMemo(() => getDictOptions(diccionarios, 'Sub Categoria Hogar'), [diccionarios]);

  const [nombre, setNombre] = useState(compra.nombre);
  const [fecha, setFecha] = useState(compra.fecha);
  const [monto, setMonto] = useState(String(Math.round(compra.montoTotal)));
  const [gracia, setGracia] = useState(String(compra.mesesGracia));
  const [bancoId, setBancoId] = useState(resolveDictionaryId(diccionarios, 'Banco', compra.banco));
  const [compradorId, setCompradorId] = useState(
    resolveDictionaryId(diccionarios, 'Persona', compra.comprador)
  );
  const [categoriaId, setCategoriaId] = useState(
    resolveDictionaryId(diccionarios, 'Categoria', compra.categoria)
  );
  const [subcategoriaId, setSubcategoriaId] = useState(
    resolveDictionaryId(diccionarios, 'Sub Categoria Hogar', compra.subCategoria)
  );

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4">
      <div className="bg-white rounded-3xl max-w-md w-full p-5 space-y-3 shadow-2xl text-xs">
        <h3 className="font-bold text-slate-900 text-base">Editar Compra</h3>
        <input
          type="text"
          value={nombre}
          onChange={(e) => setNombre(e.target.value)}
          className="w-full px-3 py-2 rounded-xl border border-slate-200"
        />
        <div className="grid grid-cols-2 gap-2">
          <input
            type="date"
            value={fecha}
            onChange={(e) => setFecha(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200"
          />
          <input
            type="number"
            value={monto}
            onChange={(e) => setMonto(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200"
          />
        </div>
        <div className="grid grid-cols-2 gap-2">
          <select
            value={bancoId}
            onChange={(e) => setBancoId(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200"
          >
            {bancos.map((b) => (
              <option key={b.id} value={b.id}>
                {b.valor}
              </option>
            ))}
          </select>
          <select
            value={compradorId}
            onChange={(e) => setCompradorId(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200"
          >
            {personas.map((p) => (
              <option key={p.id} value={p.id}>
                {p.valor}
              </option>
            ))}
          </select>
        </div>
        <div className="grid grid-cols-2 gap-2">
          <select
            value={categoriaId}
            onChange={(e) => setCategoriaId(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200"
          >
            {categorias.map((c) => (
              <option key={c.id} value={c.id}>
                {c.valor}
              </option>
            ))}
          </select>
          <input
            type="number"
            value={gracia}
            onChange={(e) => setGracia(e.target.value)}
            placeholder="Meses gracia"
            className="w-full px-3 py-2 rounded-xl border border-slate-200"
          />
        </div>
        {subCats.length > 0 && (
          <select
            value={subcategoriaId}
            onChange={(e) => setSubcategoriaId(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200"
          >
            <option value="">(Sin subcategoría)</option>
            {subCats.map((s) => (
              <option key={s.id} value={s.id}>
                {s.valor}
              </option>
            ))}
          </select>
        )}
        <div className="flex justify-end gap-2 pt-2">
          <button
            onClick={onClose}
            className="px-4 py-2 rounded-xl text-slate-600 font-semibold cursor-pointer"
          >
            Cancelar
          </button>
          <button
            onClick={() =>
              onSave({
                nombre: nombre.trim(),
                fecha,
                monto: Number(monto) || 0,
                gracia: Number(gracia) || 0,
                banco: bancoId,
                comprador: compradorId,
                categoria: categoriaId,
                subcategoria: subcategoriaId,
              })
            }
            className="px-4 py-2 rounded-xl bg-sky-600 text-white font-bold cursor-pointer"
          >
            Guardar
          </button>
        </div>
      </div>
    </div>
  );
}
