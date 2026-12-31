import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  CreditCard,
  Eye,
  EyeOff,
  LayoutDashboard,
  MoreHorizontal,
  Pencil,
  PencilOff,
  ReceiptText,
  RefreshCw,
  ShieldCheck,
  User,
} from 'lucide-react';
import { ApiClient, ApiError } from './api';
import { decodeConnectionCode } from './connectionCode';
import {
  buildDefaultFilter,
  emptyFilter,
  filterCompras,
  filterCuotas,
  isAdminUser,
  personasSummary,
} from './finance';
import { Storage } from './storage';
import type {
  AppSnapshot,
  GlobalFilter,
  ManagedUser,
  UserProfile,
} from './types';
import { ComprasView } from './components/ComprasView';
import { CuotasView } from './components/CuotasView';
import { DashboardView } from './components/DashboardView';
import { LoginView } from './components/LoginView';
import { MoreView } from './components/MoreView';

type MainTab = 'RESUMEN' | 'CUOTAS' | 'COMPRAS' | 'MAS';

export default function App() {
  const [apiUrl, setApiUrl] = useState(() => Storage.getApiUrl());
  const [apiToken, setApiToken] = useState(() => Storage.getApiToken());
  const [sessionToken, setSessionToken] = useState(() => Storage.getSessionToken());
  const [currentUser, setCurrentUser] = useState<UserProfile | null>(() => Storage.getSavedUser());

  const [loginBusy, setLoginBusy] = useState(false);
  const [loginError, setLoginError] = useState<string | null>(null);
  const [loginInfo, setLoginInfo] = useState<string | null>(null);

  const [activeTab, setActiveTab] = useState<MainTab>('RESUMEN');
  const [snapshot, setSnapshot] = useState<AppSnapshot>(() => Storage.loadSnapshot());
  const [managedUsers, setManagedUsers] = useState<ManagedUser[]>([]);
  const [filter, setFilter] = useState<GlobalFilter>(() => emptyFilter());
  const [hasInitFilter, setHasInitFilter] = useState(false);
  const [isSyncing, setIsSyncing] = useState(false);
  const [toast, setToast] = useState<string | null>(null);
  const [showProfileModal, setShowProfileModal] = useState(false);

  const [hideAmounts, setHideAmounts] = useState(() => Storage.isHideAmounts());
  const [localReadOnly, setLocalReadOnly] = useState(() => Storage.isLocalReadOnly());

  const showToast = useCallback((msg: string) => {
    setToast(msg);
  }, []);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 3500);
    return () => clearTimeout(t);
  }, [toast]);

  // Capturar enlace mágico #connect=STC1:... para autoconfigurar en 1 toque
  useEffect(() => {
    const hash = window.location.hash || '';
    const match = hash.match(/connect=([^&]+)/);
    if (match) {
      const code = decodeURIComponent(match[1]);
      const parsed = decodeConnectionCode(code);
      if (parsed) {
        Storage.setApiUrl(parsed.url);
        Storage.setApiToken(parsed.token);
        setApiUrl(parsed.url);
        setApiToken(parsed.token);
        setLoginInfo('Conexión configurada automáticamente. Ingresa tu RUT y contraseña.');
        window.history.replaceState(null, '', window.location.pathname);
      }
    }
  }, []);

  const handleLogout = useCallback((reason?: string) => {
    Storage.clearSession();
    setSessionToken('');
    setCurrentUser(null);
    setSnapshot({ compras: [], cuotas: [], diccionarios: [], meta: null, user: null, lastSyncMillis: 0 });
    setManagedUsers([]);
    setHasInitFilter(false);
    setShowProfileModal(false);
    setLoginError(reason || null);
    setLoginInfo(reason ? null : 'Sesión cerrada correctamente.');
  }, []);

  const handleApiError = useCallback(
    (err: unknown, prefix = 'Error') => {
      if (err instanceof ApiError && err.isSessionInvalid) {
        handleLogout(err.message);
      } else {
        const msg = err instanceof Error ? err.message : String(err);
        showToast(`${prefix}: ${msg}`);
      }
    },
    [handleLogout, showToast]
  );

  const syncFromServer = useCallback(
    async (notifySuccess = true) => {
      if (!apiUrl.startsWith('https://') || !apiToken || !sessionToken) return;
      setIsSyncing(true);
      try {
        const fresh = await ApiClient.fetchAppData(apiUrl, apiToken, sessionToken);
        Storage.saveSnapshot(fresh);
        setSnapshot(fresh);
        if (fresh.user) {
          setCurrentUser(fresh.user);
          Storage.updateUserProfile(fresh.user);
        }
        if (!hasInitFilter && fresh.cuotas.length > 0) {
          setFilter(buildDefaultFilter(fresh.cuotas, fresh.diccionarios));
          setHasInitFilter(true);
        }
        if (notifySuccess) {
          showToast(`Sincronizado: ${fresh.compras.length} compras, ${fresh.cuotas.length} cuotas`);
        }
      } catch (e) {
        handleApiError(e, 'Error al sincronizar');
      } finally {
        setIsSyncing(false);
      }
    },
    [apiUrl, apiToken, sessionToken, hasInitFilter, handleApiError, showToast]
  );

  useEffect(() => {
    if (!currentUser || !sessionToken) return;
    if (!hasInitFilter && snapshot.cuotas.length > 0) {
      setFilter(buildDefaultFilter(snapshot.cuotas, snapshot.diccionarios));
      setHasInitFilter(true);
    }
    syncFromServer(false);
  }, [sessionToken]);

  const defaultFilter = useMemo(
    () => buildDefaultFilter(snapshot.cuotas, snapshot.diccionarios),
    [snapshot.cuotas, snapshot.diccionarios]
  );

  const filteredCuotas = useMemo(
    () => filterCuotas(snapshot.cuotas, snapshot.compras, filter),
    [snapshot.cuotas, snapshot.compras, filter]
  );

  const filteredCompras = useMemo(
    () => filterCompras(snapshot.compras, filteredCuotas, filter),
    [snapshot.compras, filteredCuotas, filter]
  );

  const isAdmin = isAdminUser(currentUser);
  const serverReadOnly = snapshot.meta?.readOnly ?? true;
  const effectiveReadOnly = !isAdmin || localReadOnly || serverReadOnly;

  const runMutation = async (fn: () => Promise<string>) => {
    if (!isAdmin) {
      showToast('Solo un Administrador puede realizar cambios.');
      return;
    }
    setIsSyncing(true);
    try {
      const msg = await fn();
      showToast(msg);
      await syncFromServer(false);
    } catch (e) {
      handleApiError(e);
      setIsSyncing(false);
    }
  };

  if (!currentUser || !sessionToken) {
    return (
      <LoginView
        initialUrl={apiUrl}
        initialToken={apiToken}
        isBusy={loginBusy}
        errorMessage={loginError}
        infoMessage={loginInfo}
        onSaveConnection={(u, t) => {
          Storage.setApiUrl(u);
          Storage.setApiToken(t);
          setApiUrl(u);
          setApiToken(t);
        }}
        onTestConnection={async (u, t) => {
          setLoginBusy(true);
          setLoginError(null);
          setLoginInfo(null);
          try {
            const meta = await ApiClient.ping(u, t);
            setLoginInfo(`Conectado a "${meta.sheetName}" (${meta.env}). Ingresa tu RUT y clave.`);
          } catch (e) {
            setLoginError(e instanceof Error ? e.message : String(e));
          } finally {
            setLoginBusy(false);
          }
        }}
        onLogin={async (u, t, rut, pass) => {
          setLoginBusy(true);
          setLoginError(null);
          setLoginInfo(null);
          try {
            Storage.clearSession();
            const res = await ApiClient.login(u, t, rut, pass);
            Storage.setApiUrl(u);
            Storage.setApiToken(t);
            Storage.saveSession(res.sessionToken, res.user);
            setApiUrl(u);
            setApiToken(t);
            setSessionToken(res.sessionToken);
            setCurrentUser(res.user);
          } catch (e) {
            setLoginError(e instanceof Error ? e.message : String(e));
          } finally {
            setLoginBusy(false);
          }
        }}
      />
    );
  }

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col">
      {/* Header superior */}
      <header className="sticky top-0 z-30 bg-white/95 backdrop-blur border-b border-slate-200">
        <div className="max-w-5xl mx-auto px-4 py-2.5 flex items-center justify-between gap-2">
          <div className="flex items-center gap-2.5 min-w-0">
            <div className="w-9 h-9 rounded-xl bg-sky-50 border border-sky-200 flex items-center justify-center shrink-0">
              <CreditCard className="w-5 h-5 text-sky-600" />
            </div>
            <div className="min-w-0">
              <div className="font-extrabold text-sm sm:text-base text-slate-900 truncate">
                Seguimiento TC
              </div>
              <div className="text-[11px] text-slate-400 hidden sm:block">
                App Web Multiusuario • Google Sheets
              </div>
            </div>
          </div>

          <div className="flex items-center gap-1.5">
            {/* Botón Lápiz (solo ADMIN): activa/pausa edición temporalmente */}
            {isAdmin && (
              <button
                onClick={() => {
                  const nextReadOnly = !localReadOnly;
                  setLocalReadOnly(nextReadOnly);
                  Storage.setLocalReadOnly(nextReadOnly);
                  if (nextReadOnly) {
                    showToast('Edición pausada (Modo Solo Lectura temporal)');
                  } else if (serverReadOnly) {
                    showToast('Edición local activada (servidor aún en Solo Lectura)');
                  } else {
                    showToast('Modo Edición activado');
                  }
                }}
                title={localReadOnly ? 'Activar edición' : 'Pausar edición (Solo Lectura)'}
                className={`p-2 rounded-xl border transition cursor-pointer ${
                  !localReadOnly
                    ? 'bg-emerald-50 border-emerald-200 text-emerald-700 hover:bg-emerald-100'
                    : 'bg-white border-slate-200 text-slate-400 hover:text-slate-600'
                }`}
              >
                {localReadOnly ? <PencilOff className="w-4 h-4" /> : <Pencil className="w-4 h-4" />}
              </button>
            )}

            {/* Ojo de privacidad */}
            <button
              onClick={() => {
                const next = !hideAmounts;
                setHideAmounts(next);
                Storage.setHideAmounts(next);
              }}
              title={hideAmounts ? 'Mostrar montos' : 'Ocultar montos'}
              className={`p-2 rounded-xl border transition cursor-pointer ${
                hideAmounts
                  ? 'bg-sky-50 border-sky-200 text-sky-600'
                  : 'bg-white border-slate-200 text-slate-500 hover:text-sky-600'
              }`}
            >
              {hideAmounts ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
            </button>

            {/* Chip de usuario */}
            <button
              onClick={() => setShowProfileModal(true)}
              className={`inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-xl border text-xs font-bold cursor-pointer ${
                isAdmin
                  ? 'bg-emerald-50 border-emerald-200 text-emerald-700'
                  : 'bg-sky-50 border-sky-200 text-sky-700'
              }`}
            >
              {isAdmin ? <ShieldCheck className="w-3.5 h-3.5" /> : <User className="w-3.5 h-3.5" />}
              <span className="max-w-[90px] truncate">
                {isAdmin ? 'Admin' : currentUser.nombre}
              </span>
            </button>

            {/* Sync */}
            <button
              onClick={() => syncFromServer(true)}
              disabled={isSyncing}
              title="Sincronizar con Google Sheets"
              className="p-2 rounded-xl bg-white border border-slate-200 text-sky-600 hover:bg-sky-50 cursor-pointer"
            >
              <RefreshCw className={`w-4 h-4 ${isSyncing ? 'animate-spin' : ''}`} />
            </button>
          </div>
        </div>
        {isSyncing && <div className="h-0.5 bg-sky-600 animate-pulse w-full" />}
      </header>

      {/* Contenido principal */}
      <main className="flex-1 max-w-5xl w-full mx-auto px-4 pt-4">
        {activeTab === 'RESUMEN' && (
          <DashboardView
            allCuotas={snapshot.cuotas}
            filteredCuotas={filteredCuotas}
            filter={filter}
            defaultFilter={defaultFilter}
            meta={snapshot.meta}
            lastSyncMillis={snapshot.lastSyncMillis}
            currentUser={currentUser}
            effectiveReadOnly={effectiveReadOnly}
            hideAmounts={hideAmounts}
            onFilterChange={setFilter}
            onGoCuotas={() => setActiveTab('CUOTAS')}
            onNotify={showToast}
          />
        )}

        {activeTab === 'CUOTAS' && (
          <CuotasView
            allCuotas={snapshot.cuotas}
            filteredCuotas={filteredCuotas}
            diccionarios={snapshot.diccionarios}
            filter={filter}
            defaultFilter={defaultFilter}
            effectiveReadOnly={effectiveReadOnly}
            hideAmounts={hideAmounts}
            isBusy={isSyncing}
            onFilterChange={setFilter}
            onChangeStatus={(id, st) =>
              runMutation(() => ApiClient.updateCuotaStatus(apiUrl, apiToken, sessionToken, id, st))
            }
            onUpdateCuota={(id, p) =>
              runMutation(() => ApiClient.updateCuota(apiUrl, apiToken, sessionToken, id, p))
            }
            onDeleteCuota={(id) =>
              runMutation(() => ApiClient.deleteCuota(apiUrl, apiToken, sessionToken, id))
            }
          />
        )}

        {activeTab === 'COMPRAS' && (
          <ComprasView
            compras={filteredCompras}
            allCuotas={snapshot.cuotas}
            diccionarios={snapshot.diccionarios}
            filter={filter}
            defaultFilter={defaultFilter}
            effectiveReadOnly={effectiveReadOnly}
            hideAmounts={hideAmounts}
            isBusy={isSyncing}
            onFilterChange={setFilter}
            onCreateCompra={(p) =>
              runMutation(() => ApiClient.registrarCompra(apiUrl, apiToken, sessionToken, p))
            }
            onCreateSplitCompra={(items) =>
              runMutation(() => ApiClient.registrarCompraMultiple(apiUrl, apiToken, sessionToken, items))
            }
            onUpdateCompra={(id, p) =>
              runMutation(() => ApiClient.updateCompra(apiUrl, apiToken, sessionToken, id, p))
            }
            onDeleteCompra={(id) =>
              runMutation(() => ApiClient.deleteCompra(apiUrl, apiToken, sessionToken, id))
            }
            onImportarMasivo={async () => {
              if (!isAdmin) {
                showToast('Solo un Administrador puede ejecutar la importación masiva.');
                return null;
              }
              setIsSyncing(true);
              try {
                const res = await ApiClient.importarComprasMasivas(apiUrl, apiToken, sessionToken);
                showToast(res.message);
                if (res.status === 'ok') {
                  await syncFromServer(false);
                } else {
                  setIsSyncing(false);
                }
                return res;
              } catch (e) {
                handleApiError(e, 'Error al importar');
                setIsSyncing(false);
                return null;
              }
            }}
          />
        )}

        {activeTab === 'MAS' && (
          <MoreView
            filteredCuotas={filteredCuotas}
            diccionarios={snapshot.diccionarios}
            usuarios={managedUsers}
            currentUser={currentUser}
            meta={snapshot.meta}
            apiUrl={apiUrl}
            apiToken={apiToken}
            localReadOnly={localReadOnly}
            effectiveReadOnly={effectiveReadOnly}
            hideAmounts={hideAmounts}
            isBusy={isSyncing}
            onLogout={() => handleLogout()}
            onChangePassword={async (curPass, newPass) => {
              setIsSyncing(true);
              try {
                const msg = await ApiClient.changeOwnPassword(
                  apiUrl,
                  apiToken,
                  sessionToken,
                  curPass,
                  newPass
                );
                showToast(msg);
              } catch (e) {
                if (e instanceof ApiError && e.isSessionInvalid) {
                  handleLogout(e.message);
                }
                throw e;
              } finally {
                setIsSyncing(false);
              }
            }}
            onSaveConfig={(u, t) => {
              Storage.setApiUrl(u);
              Storage.setApiToken(t);
              setApiUrl(u);
              setApiToken(t);
            }}
            onTestConnection={async (u, t) => {
              setIsSyncing(true);
              try {
                const meta = await ApiClient.ping(u, t, sessionToken);
                setSnapshot((s) => ({ ...s, meta }));
                showToast(`OK: "${meta.sheetName}" (${meta.env}) • ${meta.totalUsuarios} usuarios`);
              } catch (e) {
                handleApiError(e, 'Error de conexión');
              } finally {
                setIsSyncing(false);
              }
            }}
            onSyncNow={() => syncFromServer(true)}
            onNotify={showToast}
            onToggleLocalReadOnly={(v) => {
              setLocalReadOnly(v);
              Storage.setLocalReadOnly(v);
            }}
            onToggleHideAmounts={(v) => {
              setHideAmounts(v);
              Storage.setHideAmounts(v);
            }}
            onUpdateDict={(p) =>
              runMutation(async () => {
                await ApiClient.updateDiccionario(apiUrl, apiToken, sessionToken, p);
                return 'Mantenedor actualizado';
              })
            }
            onRefreshUsers={async () => {
              if (!isAdmin) return;
              setIsSyncing(true);
              try {
                const list = await ApiClient.fetchUsuarios(apiUrl, apiToken, sessionToken);
                setManagedUsers(list);
              } catch (e) {
                handleApiError(e, 'Error al cargar usuarios');
              } finally {
                setIsSyncing(false);
              }
            }}
            onUpsertUser={async (p) => {
              setIsSyncing(true);
              try {
                const updated = await ApiClient.upsertUsuario(apiUrl, apiToken, sessionToken, p);
                setManagedUsers(updated);
                showToast(`Usuario "${p.nombre}" guardado en Google Sheets`);
              } catch (e) {
                handleApiError(e, 'Error al guardar usuario');
              } finally {
                setIsSyncing(false);
              }
            }}
            onDeleteUser={async (rut) => {
              setIsSyncing(true);
              try {
                const updated = await ApiClient.deleteUsuario(apiUrl, apiToken, sessionToken, rut);
                setManagedUsers(updated);
                showToast('Usuario eliminado');
              } catch (e) {
                handleApiError(e, 'Error al eliminar usuario');
              } finally {
                setIsSyncing(false);
              }
            }}
          />
        )}
      </main>

      {/* Navegación inferior */}
      <nav className="fixed bottom-0 inset-x-0 z-30 bg-white/95 backdrop-blur border-t border-slate-200">
        <div className="max-w-5xl mx-auto grid grid-cols-4">
          {(
            [
              { id: 'RESUMEN', label: 'Resumen', icon: LayoutDashboard },
              { id: 'CUOTAS', label: 'Cuotas', icon: ReceiptText },
              { id: 'COMPRAS', label: 'Compras', icon: CreditCard },
              { id: 'MAS', label: 'Más', icon: MoreHorizontal },
            ] as const
          ).map((tab) => {
            const Icon = tab.icon;
            const sel = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveTab(tab.id)}
                className={`py-2.5 flex flex-col items-center gap-0.5 text-[11px] font-semibold transition cursor-pointer ${
                  sel ? 'text-sky-600' : 'text-slate-400 hover:text-slate-600'
                }`}
              >
                <span
                  className={`w-6 h-0.5 rounded-full mb-0.5 ${sel ? 'bg-sky-600' : 'bg-transparent'}`}
                />
                <Icon className="w-5 h-5" />
                <span>{tab.label}</span>
              </button>
            );
          })}
        </div>
      </nav>

      {/* Modal rápido de perfil */}
      {showProfileModal && (
        <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-sm w-full p-5 space-y-3 shadow-2xl">
            <h3 className="font-bold text-slate-900 text-base">{currentUser.nombre}</h3>
            <div className="text-xs text-slate-600 space-y-1">
              <div>RUT / Usuario: <strong>{currentUser.rut}</strong></div>
              <div>
                Rol:{' '}
                <strong className={isAdmin ? 'text-emerald-700' : 'text-sky-700'}>
                  {isAdmin ? 'Administrador (edición habilitada)' : 'Consulta (solo lectura)'}
                </strong>
              </div>
              <div>Personas visibles: <strong>{personasSummary(currentUser)}</strong></div>
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <button
                onClick={() => setShowProfileModal(false)}
                className="px-4 py-2 rounded-xl text-xs font-semibold text-slate-600 cursor-pointer"
              >
                Cerrar
              </button>
              <button
                onClick={() => handleLogout()}
                className="px-4 py-2 rounded-xl bg-rose-600 text-white text-xs font-bold cursor-pointer"
              >
                Cerrar Sesión
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Toast */}
      {toast && (
        <div className="fixed bottom-20 left-1/2 -translate-x-1/2 z-50 bg-slate-900 text-white text-xs font-semibold px-4 py-2.5 rounded-2xl shadow-xl max-w-[90vw] text-center">
          {toast}
        </div>
      )}
    </div>
  );
}
