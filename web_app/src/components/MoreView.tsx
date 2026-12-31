import { useEffect, useMemo, useState } from 'react';
import {
  Cloud,
  Copy,
  Eye,
  EyeOff,
  KeyRound,
  Link2,
  LogOut,
  Pencil,
  Plus,
  RefreshCw,
  Trash2,
  X,
} from 'lucide-react';
import { buildMagicConnectLink, encodeConnectionCode } from '../connectionCode';
import {
  buildCalendarByPersona,
  formatClpDisplay,
  formatMonthLabel,
  isAdminUser,
  personasSummary,
} from '../finance';
import type {
  ApiMeta,
  Cuota,
  DiccionarioItem,
  ManagedUser,
  UpsertUserPayload,
  UserProfile,
} from '../types';

type SubTab = 'CALENDARIO' | 'USUARIOS' | 'MANTENEDORES' | 'CONFIG';

interface Props {
  filteredCuotas: Cuota[];
  diccionarios: DiccionarioItem[];
  usuarios: ManagedUser[];
  currentUser: UserProfile;
  meta: ApiMeta | null;
  apiUrl: string;
  apiToken: string;
  localReadOnly: boolean;
  effectiveReadOnly: boolean;
  hideAmounts: boolean;
  isBusy: boolean;
  onLogout: () => void;
  onChangePassword: (currentPassword: string, newPassword: string) => Promise<void>;
  onSaveConfig: (url: string, token: string) => void;
  onTestConnection: (url: string, token: string) => void;
  onSyncNow: () => void;
  onNotify: (msg: string) => void;
  onToggleLocalReadOnly: (v: boolean) => void;
  onToggleHideAmounts: (v: boolean) => void;
  onUpdateDict: (payload: {
    id: string;
    tipo: string;
    valor: string;
    habilitado: string;
    icono: string;
  }) => void;
  onRefreshUsers: () => void;
  onUpsertUser: (payload: UpsertUserPayload) => void;
  onDeleteUser: (rut: string) => void;
}

export function MoreView(props: Props) {
  const isAdmin = isAdminUser(props.currentUser);
  const tabs: Array<{ id: SubTab; label: string }> = isAdmin
    ? [
        { id: 'CALENDARIO', label: 'Calendario' },
        { id: 'USUARIOS', label: 'Usuarios' },
        { id: 'MANTENEDORES', label: 'Mantenedores' },
        { id: 'CONFIG', label: 'Cuenta y Config' },
      ]
    : [
        { id: 'CALENDARIO', label: 'Calendario' },
        { id: 'CONFIG', label: 'Cuenta y Config' },
      ];

  const [sub, setSub] = useState<SubTab>('CALENDARIO');
  const activeSub: SubTab = tabs.some((t) => t.id === sub) ? sub : 'CALENDARIO';

  return (
    <div className="space-y-4 pb-24">
      <div className="flex items-center gap-2 overflow-x-auto no-scrollbar">
        {tabs.map((t) => {
          const sel = activeSub === t.id;
          return (
            <button
              key={t.id}
              onClick={() => setSub(t.id)}
              className={`shrink-0 px-3.5 py-1.5 rounded-xl text-xs font-bold border transition cursor-pointer ${
                sel
                  ? 'bg-sky-600 text-white border-sky-600'
                  : 'bg-white text-slate-600 border-slate-200 hover:border-sky-300'
              }`}
            >
              {t.label}
            </button>
          );
        })}
      </div>

      {activeSub === 'CALENDARIO' && (
        <CalendarSubView filteredCuotas={props.filteredCuotas} hideAmounts={props.hideAmounts} />
      )}

      {activeSub === 'USUARIOS' && isAdmin && (
        <UsersSubView
          usuarios={props.usuarios}
          diccionarios={props.diccionarios}
          currentUserRut={props.currentUser.rut}
          canEdit={!props.effectiveReadOnly && !props.isBusy}
          isBusy={props.isBusy}
          onRefresh={props.onRefreshUsers}
          onUpsert={props.onUpsertUser}
          onDelete={props.onDeleteUser}
        />
      )}

      {activeSub === 'MANTENEDORES' && isAdmin && (
        <MantenedoresSubView
          diccionarios={props.diccionarios}
          canEdit={!props.effectiveReadOnly && !props.isBusy}
          onUpdateDict={props.onUpdateDict}
        />
      )}

      {activeSub === 'CONFIG' && (
        <ConfigSubView
          currentUser={props.currentUser}
          meta={props.meta}
          apiUrl={props.apiUrl}
          apiToken={props.apiToken}
          localReadOnly={props.localReadOnly}
          hideAmounts={props.hideAmounts}
          isBusy={props.isBusy}
          onLogout={props.onLogout}
          onChangePassword={props.onChangePassword}
          onSaveConfig={props.onSaveConfig}
          onTestConnection={props.onTestConnection}
          onSyncNow={props.onSyncNow}
          onNotify={props.onNotify}
          onToggleLocalReadOnly={props.onToggleLocalReadOnly}
          onToggleHideAmounts={props.onToggleHideAmounts}
        />
      )}
    </div>
  );
}

function CalendarSubView({
  filteredCuotas,
  hideAmounts,
}: {
  filteredCuotas: Cuota[];
  hideAmounts: boolean;
}) {
  const { months, byPersona } = useMemo(
    () => buildCalendarByPersona(filteredCuotas, 12),
    [filteredCuotas]
  );

  if (byPersona.length === 0) {
    return (
      <div className="bg-white rounded-2xl border border-slate-200 p-8 text-center text-xs text-slate-400">
        Sin datos para el calendario con el filtro actual.
      </div>
    );
  }

  return (
    <div className="space-y-3">
      {byPersona.map(([persona, monthMap]) => {
        const total = Array.from(monthMap.values()).reduce((acc, c) => acc + c.total, 0);
        return (
          <div key={persona} className="bg-white rounded-2xl border border-slate-200 p-4 space-y-3">
            <div className="flex items-center justify-between">
              <span className="font-bold text-slate-900 text-sm">{persona}</span>
              <span className="font-extrabold text-sky-700 text-sm">
                {formatClpDisplay(total, hideAmounts)}
              </span>
            </div>
            <div className="flex gap-2 overflow-x-auto no-scrollbar pb-1">
              {months.map((m) => {
                const cell = monthMap.get(m);
                if (!cell || cell.total <= 0) return null;
                return (
                  <div
                    key={m}
                    className="shrink-0 min-w-[120px] rounded-xl bg-slate-50 border border-slate-200 p-2.5 space-y-0.5"
                  >
                    <div className="text-[11px] font-bold text-slate-700">{formatMonthLabel(m)}</div>
                    <div className="text-xs font-extrabold text-slate-900">
                      {formatClpDisplay(cell.total, hideAmounts)}
                    </div>
                    {cell.paid > 0 && (
                      <div className="text-[10px] text-emerald-700">
                        Pag: {formatClpDisplay(cell.paid, hideAmounts)}
                      </div>
                    )}
                    {cell.pending > 0 && (
                      <div className="text-[10px] text-amber-700">
                        Pen: {formatClpDisplay(cell.pending, hideAmounts)}
                      </div>
                    )}
                    {cell.late > 0 && (
                      <div className="text-[10px] text-rose-700">
                        Atr: {formatClpDisplay(cell.late, hideAmounts)}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          </div>
        );
      })}
    </div>
  );
}

function normRut(raw: string): string {
  return raw.trim().replace(/[.\-\s]/g, '').toUpperCase();
}

function UsersSubView({
  usuarios,
  diccionarios,
  currentUserRut,
  canEdit,
  isBusy,
  onRefresh,
  onUpsert,
  onDelete,
}: {
  usuarios: ManagedUser[];
  diccionarios: DiccionarioItem[];
  currentUserRut: string;
  canEdit: boolean;
  isBusy: boolean;
  onRefresh: () => void;
  onUpsert: (p: UpsertUserPayload) => void;
  onDelete: (rut: string) => void;
}) {
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<ManagedUser | null>(null);
  const [deleting, setDeleting] = useState<ManagedUser | null>(null);

  useEffect(() => {
    if (usuarios.length === 0) onRefresh();
  }, []);

  const availablePersonas = useMemo(
    () =>
      Array.from(
        new Set(
          diccionarios
            .filter((d) => d.tipo.toLowerCase() === 'persona')
            .map((d) => d.valor.trim())
            .filter(Boolean)
        )
      ).sort((a, b) => a.localeCompare(b, 'es')),
    [diccionarios]
  );

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between">
        <span className="text-xs font-semibold text-slate-500">
          {usuarios.length} usuario(s) en hoja Usuarios
        </span>
        <div className="flex items-center gap-2">
          <button
            onClick={onRefresh}
            disabled={isBusy}
            className="p-2 rounded-xl bg-white border border-slate-200 text-sky-600 hover:bg-sky-50 cursor-pointer"
          >
            <RefreshCw className={`w-4 h-4 ${isBusy ? 'animate-spin' : ''}`} />
          </button>
          {canEdit && (
            <button
              onClick={() => setCreating(true)}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl bg-sky-600 hover:bg-sky-700 text-white text-xs font-bold cursor-pointer"
            >
              <Plus className="w-4 h-4" /> Nuevo Usuario
            </button>
          )}
        </div>
      </div>

      <div className="space-y-2.5">
        {usuarios.map((u) => {
          const isSelf = normRut(u.rut) === normRut(currentUserRut);
          const isAdmin = u.rol.toUpperCase() === 'ADMIN';
          const enabled = u.habilitado.toLowerCase().startsWith('s');
          const labels =
            isAdmin || u.personasPermitidas.some((p) => p === '*' || p.toUpperCase() === 'TODOS')
              ? ['Todas las personas (*)']
              : u.personasPermitidas.length > 0
                ? u.personasPermitidas
                : ['Sin personas asignadas'];

          return (
            <div
              key={u.rut}
              className={`bg-white rounded-2xl border p-4 space-y-2.5 ${
                isAdmin ? 'border-emerald-200' : 'border-slate-200'
              }`}
            >
              <div className="flex items-start justify-between gap-2">
                <div>
                  <div className="flex items-center gap-1.5">
                    <span className="font-bold text-slate-900 text-sm">{u.nombre}</span>
                    {isSelf && (
                      <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-sky-50 text-sky-700 border border-sky-200">
                        TÚ
                      </span>
                    )}
                  </div>
                  <div className="text-xs text-slate-500">RUT / Usuario: {u.rut}</div>
                </div>
                <div className="flex gap-1.5">
                  <span
                    className={`text-[10px] font-bold px-2 py-0.5 rounded-full border ${
                      isAdmin
                        ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                        : 'bg-slate-100 text-slate-600 border-slate-200'
                    }`}
                  >
                    {u.rol}
                  </span>
                  {!enabled && (
                    <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-rose-50 text-rose-700 border border-rose-200">
                      INACTIVO
                    </span>
                  )}
                </div>
              </div>

              <div className="flex flex-wrap gap-1.5">
                {labels.map((p) => (
                  <span
                    key={p}
                    className="text-[11px] font-semibold px-2.5 py-0.5 rounded-lg bg-sky-50 text-sky-700 border border-sky-200"
                  >
                    {p}
                  </span>
                ))}
              </div>

              {u.notas && <div className="text-[11px] text-slate-400">{u.notas}</div>}

              {canEdit && (
                <div className="flex justify-end gap-2 pt-1 border-t border-slate-100">
                  <button
                    onClick={() => setEditing(u)}
                    className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold text-sky-700 hover:bg-sky-50 cursor-pointer"
                  >
                    <Pencil className="w-3.5 h-3.5" /> Editar
                  </button>
                  {!isSelf && (
                    <button
                      onClick={() => setDeleting(u)}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold text-rose-600 hover:bg-rose-50 cursor-pointer"
                    >
                      <Trash2 className="w-3.5 h-3.5" /> Eliminar
                    </button>
                  )}
                </div>
              )}
            </div>
          );
        })}
      </div>

      {creating && (
        <UserFormModal
          title="Nuevo Usuario"
          initial={null}
          availablePersonas={availablePersonas}
          isSelf={false}
          onClose={() => setCreating(false)}
          onSave={(p) => {
            setCreating(false);
            onUpsert(p);
          }}
        />
      )}

      {editing && (
        <UserFormModal
          title="Editar Usuario"
          initial={editing}
          availablePersonas={availablePersonas}
          isSelf={normRut(editing.rut) === normRut(currentUserRut)}
          onClose={() => setEditing(null)}
          onSave={(p) => {
            setEditing(null);
            onUpsert(p);
          }}
        />
      )}

      {deleting && (
        <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-sm w-full p-5 space-y-4 shadow-2xl">
            <h3 className="font-bold text-rose-700">Eliminar Usuario</h3>
            <p className="text-xs text-slate-600">
              ¿Seguro que deseas eliminar a <strong>{deleting.nombre}</strong> ({deleting.rut})?
            </p>
            <div className="flex justify-end gap-2">
              <button
                onClick={() => setDeleting(null)}
                className="px-4 py-2 rounded-xl text-xs font-semibold text-slate-600 cursor-pointer"
              >
                Cancelar
              </button>
              <button
                onClick={() => {
                  const r = deleting.rut;
                  setDeleting(null);
                  onDelete(r);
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

function UserFormModal({
  title,
  initial,
  availablePersonas,
  isSelf,
  onClose,
  onSave,
}: {
  title: string;
  initial: ManagedUser | null;
  availablePersonas: string[];
  isSelf: boolean;
  onClose: () => void;
  onSave: (p: UpsertUserPayload) => void;
}) {
  const isEdit = Boolean(initial);
  const [rut, setRut] = useState(initial?.rut || '');
  const [nombre, setNombre] = useState(initial?.nombre || '');
  const [password, setPassword] = useState('');
  const [showPass, setShowPass] = useState(false);
  const [rol, setRol] = useState<'ADMIN' | 'CONSULTA'>(
    initial?.rol.toUpperCase() === 'ADMIN' ? 'ADMIN' : 'CONSULTA'
  );
  const [habilitado, setHabilitado] = useState(
    initial ? initial.habilitado.toLowerCase().startsWith('s') : true
  );
  const [notas, setNotas] = useState(initial?.notas || '');

  const initAll =
    initial?.rol.toUpperCase() === 'ADMIN' ||
    Boolean(initial?.personasPermitidas.some((p) => p === '*' || p.toUpperCase() === 'TODOS'));
  const [allowAll, setAllowAll] = useState(initAll);
  const [selected, setSelected] = useState<string[]>(
    initial?.personasPermitidas.filter((p) => p !== '*' && p.toUpperCase() !== 'TODOS') || []
  );
  const [extras, setExtras] = useState('');
  const [err, setErr] = useState<string | null>(null);

  const candidates = useMemo(
    () => Array.from(new Set([...availablePersonas, ...selected])).sort((a, b) => a.localeCompare(b, 'es')),
    [availablePersonas, selected]
  );

  const submit = () => {
    const extraList = extras
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
    const finalPersonas =
      rol === 'ADMIN' || allowAll ? ['*'] : Array.from(new Set([...selected, ...extraList]));

    if (!rut.trim()) return setErr('Ingresa el RUT o usuario.');
    if (!nombre.trim()) return setErr('Ingresa el nombre visible.');
    if (!isEdit && !password.trim()) return setErr('Ingresa una contraseña.');
    if (rol !== 'ADMIN' && finalPersonas.length === 0) {
      return setErr('Selecciona al menos una persona permitida.');
    }

    onSave({
      originalRut: initial?.rut || '',
      rut: rut.trim(),
      nombre: nombre.trim(),
      password,
      rol,
      personasPermitidas: finalPersonas,
      habilitado: habilitado ? 'Si' : 'No',
      notas: notas.trim(),
    });
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-end sm:items-center justify-center p-0 sm:p-4">
      <div className="bg-white w-full sm:max-w-md max-h-[90vh] rounded-t-3xl sm:rounded-3xl flex flex-col overflow-hidden shadow-2xl">
        <div className="px-5 py-4 border-b border-slate-100 flex items-center justify-between">
          <h3 className="font-bold text-slate-900">{title}</h3>
          <button onClick={onClose} className="p-1 text-slate-400 hover:bg-slate-100 rounded-lg cursor-pointer">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="p-5 overflow-y-auto space-y-3 text-xs">
          <input
            type="text"
            value={rut}
            onChange={(e) => {
              setRut(e.target.value);
              setErr(null);
            }}
            placeholder="RUT o Usuario (Ej: 11.111.111-1 o admin)"
            className="w-full px-3 py-2 rounded-xl border border-slate-200"
          />
          <input
            type="text"
            value={nombre}
            onChange={(e) => {
              setNombre(e.target.value);
              setErr(null);
            }}
            placeholder="Nombre visible (Ej: Abuelita, Tía Lore)"
            className="w-full px-3 py-2 rounded-xl border border-slate-200"
          />
          <div className="relative">
            <input
              type={showPass ? 'text' : 'password'}
              value={password}
              onChange={(e) => {
                setPassword(e.target.value);
                setErr(null);
              }}
              placeholder={isEdit ? 'Nueva contraseña (opcional)' : 'Contraseña'}
              className="w-full px-3 pr-9 py-2 rounded-xl border border-slate-200"
            />
            <button
              type="button"
              onClick={() => setShowPass(!showPass)}
              className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 cursor-pointer"
            >
              {showPass ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
            </button>
          </div>

          <div className="flex gap-2">
            <button
              type="button"
              disabled={isSelf}
              onClick={() => setRol('CONSULTA')}
              className={`flex-1 py-2 rounded-xl font-bold border cursor-pointer ${
                rol === 'CONSULTA'
                  ? 'bg-sky-600 text-white border-sky-600'
                  : 'bg-slate-50 text-slate-600 border-slate-200'
              }`}
            >
              Consulta (Solo Lectura)
            </button>
            <button
              type="button"
              onClick={() => {
                setRol('ADMIN');
                setAllowAll(true);
              }}
              className={`flex-1 py-2 rounded-xl font-bold border cursor-pointer ${
                rol === 'ADMIN'
                  ? 'bg-emerald-600 text-white border-emerald-600'
                  : 'bg-slate-50 text-slate-600 border-slate-200'
              }`}
            >
              Administrador
            </button>
          </div>

          <label className="flex items-center gap-2 font-semibold text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              checked={allowAll || rol === 'ADMIN'}
              disabled={rol === 'ADMIN'}
              onChange={(e) => setAllowAll(e.target.checked)}
            />
            Todas las personas (*)
          </label>

          {!allowAll && rol !== 'ADMIN' && (
            <div className="space-y-2">
              <div className="flex flex-wrap gap-1.5">
                {candidates.map((p) => {
                  const sel = selected.includes(p);
                  return (
                    <button
                      key={p}
                      type="button"
                      onClick={() =>
                        setSelected(sel ? selected.filter((x) => x !== p) : [...selected, p])
                      }
                      className={`px-2.5 py-1 rounded-lg border font-medium cursor-pointer ${
                        sel
                          ? 'bg-sky-600 text-white border-sky-600'
                          : 'bg-slate-50 text-slate-700 border-slate-200'
                      }`}
                    >
                      {p}
                    </button>
                  );
                })}
              </div>
              <input
                type="text"
                value={extras}
                onChange={(e) => setExtras(e.target.value)}
                placeholder="Otras personas separadas por coma (opcional)"
                className="w-full px-3 py-2 rounded-xl border border-slate-200"
              />
            </div>
          )}

          <label className="flex items-center justify-between py-1 font-semibold text-slate-700">
            <span>Usuario habilitado</span>
            <input
              type="checkbox"
              checked={habilitado}
              disabled={isSelf}
              onChange={(e) => setHabilitado(e.target.checked)}
            />
          </label>

          <input
            type="text"
            value={notas}
            onChange={(e) => setNotas(e.target.value)}
            placeholder="Notas (opcional)"
            className="w-full px-3 py-2 rounded-xl border border-slate-200"
          />

          {err && <p className="text-rose-600 font-bold">{err}</p>}
        </div>

        <div className="px-5 py-3.5 border-t border-slate-100 flex justify-end gap-2 bg-slate-50">
          <button
            onClick={onClose}
            className="px-4 py-2 rounded-xl text-xs font-semibold text-slate-600 cursor-pointer"
          >
            Cancelar
          </button>
          <button
            onClick={submit}
            className="px-5 py-2 rounded-xl bg-sky-600 text-white text-xs font-bold cursor-pointer"
          >
            Guardar
          </button>
        </div>
      </div>
    </div>
  );
}

function MantenedoresSubView({
  diccionarios,
  canEdit,
  onUpdateDict,
}: {
  diccionarios: DiccionarioItem[];
  canEdit: boolean;
  onUpdateDict: (payload: {
    id: string;
    tipo: string;
    valor: string;
    habilitado: string;
    icono: string;
  }) => void;
}) {
  const tipos = ['Banco', 'Persona', 'Categoria', 'Sub Categoria Hogar', 'Estado'];
  const [tipo, setTipo] = useState('Banco');
  const [newVal, setNewVal] = useState('');

  const items = useMemo(
    () =>
      diccionarios
        .filter((d) => d.tipo.toLowerCase() === tipo.toLowerCase())
        .sort((a, b) => a.valor.localeCompare(b.valor, 'es')),
    [diccionarios, tipo]
  );

  return (
    <div className="space-y-3">
      <div className="flex gap-1.5 overflow-x-auto no-scrollbar">
        {tipos.map((t) => (
          <button
            key={t}
            onClick={() => setTipo(t)}
            className={`shrink-0 px-3 py-1 rounded-xl text-xs font-semibold border cursor-pointer ${
              tipo === t
                ? 'bg-slate-900 text-white border-slate-900'
                : 'bg-white text-slate-600 border-slate-200'
            }`}
          >
            {t}
          </button>
        ))}
      </div>

      {canEdit && (
        <div className="flex gap-2">
          <input
            type="text"
            value={newVal}
            onChange={(e) => setNewVal(e.target.value)}
            placeholder={`Agregar nuevo ${tipo}...`}
            className="flex-1 px-3 py-2 text-xs bg-white rounded-xl border border-slate-200"
          />
          <button
            onClick={() => {
              if (!newVal.trim()) return;
              onUpdateDict({ id: '', tipo, valor: newVal.trim(), habilitado: 'Si', icono: '' });
              setNewVal('');
            }}
            className="px-3.5 py-2 rounded-xl bg-sky-600 text-white text-xs font-bold cursor-pointer"
          >
            Agregar
          </button>
        </div>
      )}

      <div className="space-y-2">
        {items.map((item) => (
          <div
            key={item.id}
            className="bg-white rounded-2xl border border-slate-200 px-4 py-2.5 flex items-center justify-between"
          >
            <div>
              <div className="text-sm font-semibold text-slate-900">{item.valor}</div>
              <div className="text-[11px] text-slate-400">Habilitado: {item.habilitado}</div>
            </div>
            {canEdit && (
              <button
                onClick={() =>
                  onUpdateDict({
                    id: item.id,
                    tipo: item.tipo,
                    valor: 'DELETE',
                    habilitado: item.habilitado,
                    icono: item.icono,
                  })
                }
                className="p-1.5 rounded-lg text-rose-600 hover:bg-rose-50 cursor-pointer"
              >
                <Trash2 className="w-4 h-4" />
              </button>
            )}
          </div>
        ))}
      </div>
    </div>
  );
}

function ConfigSubView({
  currentUser,
  meta,
  apiUrl,
  apiToken,
  localReadOnly,
  hideAmounts,
  isBusy,
  onLogout,
  onChangePassword,
  onSaveConfig,
  onTestConnection,
  onSyncNow,
  onNotify,
  onToggleLocalReadOnly,
  onToggleHideAmounts,
}: {
  currentUser: UserProfile;
  meta: ApiMeta | null;
  apiUrl: string;
  apiToken: string;
  localReadOnly: boolean;
  hideAmounts: boolean;
  isBusy: boolean;
  onLogout: () => void;
  onChangePassword: (currentPassword: string, newPassword: string) => Promise<void>;
  onSaveConfig: (url: string, token: string) => void;
  onTestConnection: (url: string, token: string) => void;
  onSyncNow: () => void;
  onNotify: (msg: string) => void;
  onToggleLocalReadOnly: (v: boolean) => void;
  onToggleHideAmounts: (v: boolean) => void;
}) {
  const isAdmin = isAdminUser(currentUser);
  const [url, setUrl] = useState(apiUrl);
  const [token, setToken] = useState(apiToken);
  const [showTok, setShowTok] = useState(false);
  const [showPwdModal, setShowPwdModal] = useState(false);

  const copyText = async (text: string, okMsg: string) => {
    try {
      await navigator.clipboard.writeText(text);
      onNotify(okMsg);
    } catch {
      onNotify('No se pudo copiar al portapapeles.');
    }
  };

  return (
    <div className="space-y-3">
      {/* Sesión actual */}
      <div className="bg-white rounded-2xl border border-slate-200 p-4 space-y-2.5">
        <div className="flex items-center justify-between gap-2">
          <div>
            <div className="font-bold text-slate-900">{currentUser.nombre}</div>
            <div className="text-xs text-slate-500">RUT / Usuario: {currentUser.rut}</div>
          </div>
          <span
            className={`text-[10px] font-bold px-2.5 py-1 rounded-full border ${
              isAdmin
                ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                : 'bg-sky-50 text-sky-700 border-sky-200'
            }`}
          >
            {isAdmin ? 'ADMIN' : 'SOLO CONSULTA'}
          </span>
        </div>
        <div className="text-xs text-slate-600">
          Personas visibles: <strong>{personasSummary(currentUser)}</strong>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
          <button
            onClick={() => setShowPwdModal(true)}
            disabled={isBusy}
            className="w-full py-2.5 rounded-xl border border-sky-200 text-sky-700 bg-sky-50/70 hover:bg-sky-50 text-xs font-bold inline-flex items-center justify-center gap-1.5 cursor-pointer"
          >
            <KeyRound className="w-4 h-4" /> Cambiar mi Contraseña
          </button>
          <button
            onClick={onLogout}
            className="w-full py-2.5 rounded-xl border border-rose-200 text-rose-700 bg-rose-50/50 hover:bg-rose-50 text-xs font-bold inline-flex items-center justify-center gap-1.5 cursor-pointer"
          >
            <LogOut className="w-4 h-4" /> Cerrar Sesión
          </button>
        </div>
      </div>

      {showPwdModal && (
        <ChangePasswordModal
          isBusy={isBusy}
          onClose={() => setShowPwdModal(false)}
          onSubmit={async (cur, next) => {
            await onChangePassword(cur, next);
            setShowPwdModal(false);
          }}
        />
      )}

      {/* Conexión (solo ADMIN) */}
      {isAdmin && (
        <div className="bg-white rounded-2xl border border-slate-200 p-4 space-y-3">
          <div className="font-bold text-slate-900 text-sm">Conexión Google Sheets (Api.gs)</div>
          <input
            type="url"
            value={url}
            onChange={(e) => setUrl(e.target.value)}
            placeholder="URL Web App (/exec)"
            className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200"
          />
          <div className="relative">
            <input
              type={showTok ? 'text' : 'password'}
              value={token}
              onChange={(e) => setToken(e.target.value)}
              placeholder="API_TOKEN"
              className="w-full px-3 pr-14 py-2 text-xs rounded-xl border border-slate-200"
            />
            <button
              type="button"
              onClick={() => setShowTok(!showTok)}
              className="absolute right-3 top-1/2 -translate-y-1/2 text-[11px] font-semibold text-sky-600 cursor-pointer"
            >
              {showTok ? 'Ocultar' : 'Ver'}
            </button>
          </div>
          <div className="flex gap-2">
            <button
              onClick={() => {
                onSaveConfig(url.trim(), token.trim());
                onTestConnection(url.trim(), token.trim());
              }}
              disabled={isBusy}
              className="flex-1 py-2 rounded-xl border border-slate-200 text-slate-700 text-xs font-semibold inline-flex items-center justify-center gap-1.5 cursor-pointer"
            >
              <Cloud className="w-3.5 h-3.5" /> Probar
            </button>
            <button
              onClick={() => {
                onSaveConfig(url.trim(), token.trim());
                onSyncNow();
              }}
              disabled={isBusy}
              className="flex-1 py-2 rounded-xl bg-sky-600 text-white text-xs font-bold inline-flex items-center justify-center gap-1.5 cursor-pointer"
            >
              <RefreshCw className="w-3.5 h-3.5" /> Guardar y Sync
            </button>
          </div>

          {url.trim().startsWith('https://') && token.trim() && (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 pt-1">
              <button
                type="button"
                onClick={() =>
                  copyText(
                    encodeConnectionCode(url.trim(), token.trim()),
                    'Código STC1 copiado (sirve en Android y Web).'
                  )
                }
                className="py-2 px-3 rounded-xl border border-sky-200 bg-sky-50 text-sky-700 text-xs font-bold inline-flex items-center justify-center gap-1.5 cursor-pointer"
              >
                <Copy className="w-3.5 h-3.5" /> Copiar Código STC1
              </button>
              <button
                type="button"
                onClick={() =>
                  copyText(
                    buildMagicConnectLink(url.trim(), token.trim()),
                    'Enlace mágico Web copiado. Compártelo por WhatsApp para autoconectar.'
                  )
                }
                className="py-2 px-3 rounded-xl border border-emerald-200 bg-emerald-50 text-emerald-700 text-xs font-bold inline-flex items-center justify-center gap-1.5 cursor-pointer"
              >
                <Link2 className="w-3.5 h-3.5" /> Copiar Link Mágico Web
              </button>
            </div>
          )}
        </div>
      )}

      {/* Diagnóstico */}
      {meta?.sheetName && (
        <div className="bg-white rounded-2xl border border-slate-200 p-4 space-y-1 text-xs text-slate-600">
          <div className="font-bold text-slate-900 text-sm mb-1">Planilla Enlazada</div>
          <div>
            Planilla: <strong>{meta.sheetName}</strong> (...{meta.sheetIdSuffix})
          </div>
          <div>
            Entorno: <strong>{meta.env}</strong> • API v{meta.apiVersion}
          </div>
          <div>
            Servidor Solo Lectura:{' '}
            <strong className={meta.readOnly ? 'text-sky-700' : 'text-emerald-700'}>
              {meta.readOnly ? 'SÍ (protegido)' : 'NO (escritura habilitada)'}
            </strong>
          </div>
        </div>
      )}

      {/* Privacidad */}
      <div className="bg-white rounded-2xl border border-slate-200 p-4 space-y-3">
        <div className="font-bold text-slate-900 text-sm">Privacidad y Seguridad</div>

        {isAdmin && (
          <label className="flex items-center justify-between gap-3 cursor-pointer">
            <div>
              <div className="text-xs font-bold text-slate-800">Modo Solo Lectura (App)</div>
              <div className="text-[11px] text-slate-500">
                Oculta botones de edición para evitar cambios accidentales.
              </div>
            </div>
            <input
              type="checkbox"
              checked={localReadOnly}
              onChange={(e) => onToggleLocalReadOnly(e.target.checked)}
              className="w-4 h-4 accent-sky-600"
            />
          </label>
        )}

        <label className="flex items-center justify-between gap-3 cursor-pointer">
          <div>
            <div className="text-xs font-bold text-slate-800">Ocultar Montos ($ ••••••)</div>
            <div className="text-[11px] text-slate-500">
              También puedes alternarlo con el ícono de ojo arriba.
            </div>
          </div>
          <input
            type="checkbox"
            checked={hideAmounts}
            onChange={(e) => onToggleHideAmounts(e.target.checked)}
            className="w-4 h-4 accent-sky-600"
          />
        </label>
      </div>

      <div className="text-center text-[11px] text-slate-400 pt-1">
        Seguimiento TC Web PWA v1.3.3 • $0 Cloud (GitHub Pages + Google Sheets)
      </div>
    </div>
  );
}

function ChangePasswordModal({
  isBusy,
  onClose,
  onSubmit,
}: {
  isBusy: boolean;
  onClose: () => void;
  onSubmit: (currentPass: string, newPass: string) => Promise<void>;
}) {
  const [currentPass, setCurrentPass] = useState('');
  const [newPass, setNewPass] = useState('');
  const [confirmPass, setConfirmPass] = useState('');
  const [show, setShow] = useState(false);
  const [err, setErr] = useState<string | null>(null);

  const handleSave = async () => {
    if (!currentPass) return setErr('Ingresa tu contraseña actual.');
    if (newPass.trim().length < 4) return setErr('La nueva contraseña debe tener al menos 4 caracteres.');
    if (newPass !== confirmPass) return setErr('La confirmación no coincide con la nueva contraseña.');
    if (newPass === currentPass) return setErr('La nueva contraseña debe ser distinta a la actual.');
    setErr(null);
    try {
      await onSubmit(currentPass, newPass);
    } catch (e) {
      setErr(e instanceof Error ? e.message : String(e));
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4">
      <div className="bg-white rounded-3xl max-w-sm w-full p-5 space-y-3.5 shadow-2xl text-xs">
        <div className="flex items-center justify-between">
          <h3 className="font-bold text-slate-900 text-base">Cambiar mi Contraseña</h3>
          <button onClick={onClose} className="p-1 text-slate-400 hover:bg-slate-100 rounded-lg cursor-pointer">
            <X className="w-5 h-5" />
          </button>
        </div>

        <p className="text-slate-500">
          Actualiza tu clave temporal por una personal. Se guardará cifrada (SHA-256) en el servidor.
        </p>

        <div className="space-y-2.5">
          <input
            type={show ? 'text' : 'password'}
            value={currentPass}
            onChange={(e) => {
              setCurrentPass(e.target.value);
              setErr(null);
            }}
            placeholder="Contraseña actual"
            className="w-full px-3 py-2.5 rounded-xl border border-slate-200"
          />
          <input
            type={show ? 'text' : 'password'}
            value={newPass}
            onChange={(e) => {
              setNewPass(e.target.value);
              setErr(null);
            }}
            placeholder="Nueva contraseña (mín. 4 caracteres)"
            className="w-full px-3 py-2.5 rounded-xl border border-slate-200"
          />
          <input
            type={show ? 'text' : 'password'}
            value={confirmPass}
            onChange={(e) => {
              setConfirmPass(e.target.value);
              setErr(null);
            }}
            placeholder="Confirmar nueva contraseña"
            className="w-full px-3 py-2.5 rounded-xl border border-slate-200"
          />
          <label className="inline-flex items-center gap-1.5 text-slate-600 cursor-pointer">
            <input type="checkbox" checked={show} onChange={(e) => setShow(e.target.checked)} />
            Mostrar contraseñas
          </label>
        </div>

        {err && <p className="text-rose-600 font-bold">{err}</p>}

        <div className="flex justify-end gap-2 pt-1">
          <button
            onClick={onClose}
            disabled={isBusy}
            className="px-4 py-2 rounded-xl text-slate-600 font-semibold cursor-pointer"
          >
            Cancelar
          </button>
          <button
            onClick={handleSave}
            disabled={isBusy}
            className="px-4 py-2 rounded-xl bg-sky-600 hover:bg-sky-700 disabled:opacity-50 text-white font-bold cursor-pointer"
          >
            {isBusy ? 'Guardando...' : 'Guardar Clave'}
          </button>
        </div>
      </div>
    </div>
  );
}
