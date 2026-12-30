import { useState } from 'react';
import {
  Cloud,
  CreditCard,
  Eye,
  EyeOff,
  KeyRound,
  Loader2,
  Settings,
  User,
  ClipboardPaste,
} from 'lucide-react';
import { decodeConnectionCode } from '../connectionCode';
import { HAS_EMBEDDED_CONNECTION } from '../env';

interface Props {
  initialUrl: string;
  initialToken: string;
  isBusy: boolean;
  errorMessage: string | null;
  infoMessage: string | null;
  onSaveConnection: (url: string, token: string) => void;
  onTestConnection: (url: string, token: string) => void;
  onLogin: (url: string, token: string, rut: string, password: string) => void;
}

export function LoginView({
  initialUrl,
  initialToken,
  isBusy,
  errorMessage,
  infoMessage,
  onSaveConnection,
  onTestConnection,
  onLogin,
}: Props) {
  const [url, setUrl] = useState(initialUrl);
  const [token, setToken] = useState(initialToken);
  const [quickCode, setQuickCode] = useState('');
  const [codeError, setCodeError] = useState<string | null>(null);

  const isConfigured = url.trim().startsWith('https://') && token.trim().length > 0;
  const [showConnEditor, setShowConnEditor] = useState(!isConfigured);
  const [showManual, setShowManual] = useState(false);

  const [rut, setRut] = useState('');
  const [password, setPassword] = useState('');
  const [showPass, setShowPass] = useState(false);

  const applyQuickCode = () => {
    const parsed = decodeConnectionCode(quickCode);
    if (!parsed) {
      setCodeError('Código inválido. Debe comenzar con STC1:...');
      return;
    }
    setUrl(parsed.url);
    setToken(parsed.token);
    setCodeError(null);
    onSaveConnection(parsed.url, parsed.token);
    onTestConnection(parsed.url, parsed.token);
    setShowConnEditor(false);
  };

  const pasteFromClipboard = async () => {
    try {
      const text = await navigator.clipboard.readText();
      if (text) {
        setQuickCode(text.trim());
        setCodeError(null);
      }
    } catch {
      setCodeError('No se pudo leer el portapapeles. Pega el código manualmente.');
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!rut.trim() || !password) return;
    onLogin(url.trim(), token.trim(), rut.trim(), password);
  };

  return (
    <div className="min-h-screen bg-gradient-to-b from-slate-900 via-[#1E3A5F] to-sky-700 flex items-center justify-center p-4">
      <div className="w-full max-w-md space-y-5">
        <div className="text-center space-y-2">
          <div className="mx-auto w-16 h-16 rounded-2xl bg-white/15 backdrop-blur flex items-center justify-center shadow-lg">
            <CreditCard className="w-8 h-8 text-white" />
          </div>
          <h1 className="text-2xl font-extrabold text-white tracking-tight">Seguimiento TC</h1>
          <p className="text-xs text-sky-100">
            App Web Segura por RUT y Permisos • v1.3.2
          </p>
        </div>

        <div className="bg-white rounded-3xl shadow-2xl p-6 space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-bold text-slate-900">
              {showConnEditor ? 'Conectar Google Sheets' : 'Iniciar Sesión'}
            </h2>
            <span
              className={`text-[11px] font-bold px-2.5 py-1 rounded-full border ${
                isConfigured
                  ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                  : 'bg-amber-50 text-amber-700 border-amber-200'
              }`}
            >
              {isConfigured ? 'CONECTADO' : 'SIN CONEXIÓN'}
            </span>
          </div>

          {!showConnEditor ? (
            <form onSubmit={handleSubmit} className="space-y-3.5">
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">
                  RUT o Usuario
                </label>
                <div className="relative">
                  <User className="w-4 h-4 text-sky-600 absolute left-3 top-1/2 -translate-y-1/2" />
                  <input
                    type="text"
                    value={rut}
                    onChange={(e) => setRut(e.target.value)}
                    placeholder="Ej: 19.219.952-2 o admin"
                    disabled={isBusy}
                    autoComplete="username"
                    className="w-full pl-9 pr-3 py-2.5 text-sm rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-sky-500"
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">
                  Contraseña
                </label>
                <div className="relative">
                  <KeyRound className="w-4 h-4 text-sky-600 absolute left-3 top-1/2 -translate-y-1/2" />
                  <input
                    type={showPass ? 'text' : 'password'}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="Tu contraseña"
                    disabled={isBusy}
                    autoComplete="current-password"
                    className="w-full pl-9 pr-10 py-2.5 text-sm rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-sky-500"
                  />
                  <button
                    type="button"
                    onClick={() => setShowPass(!showPass)}
                    className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 p-1"
                  >
                    {showPass ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                  </button>
                </div>
              </div>

              {errorMessage && (
                <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs font-semibold text-rose-700">
                  {errorMessage}
                </div>
              )}

              {infoMessage && (
                <div className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-xs font-semibold text-emerald-700">
                  {infoMessage}
                </div>
              )}

              <button
                type="submit"
                disabled={isBusy || !rut.trim() || !password}
                className="w-full py-3 rounded-xl bg-sky-600 hover:bg-sky-700 disabled:opacity-50 text-white font-bold text-sm flex items-center justify-center gap-2 transition cursor-pointer"
              >
                {isBusy && <Loader2 className="w-4 h-4 animate-spin" />}
                {isBusy ? 'Validando...' : 'Ingresar'}
              </button>

              {!HAS_EMBEDDED_CONNECTION && (
                <div className="pt-2 border-t border-slate-100 text-center">
                  <button
                    type="button"
                    onClick={() => setShowConnEditor(true)}
                    className="inline-flex items-center gap-1.5 text-xs text-slate-500 hover:text-sky-600 font-medium cursor-pointer"
                  >
                    <Settings className="w-3.5 h-3.5" />
                    Cambiar conexión Google Sheets
                  </button>
                </div>
              )}
            </form>
          ) : (
            <div className="space-y-3.5">
              <p className="text-xs text-slate-600">
                Pega el <strong>Código de Conexión Rápida (STC1:...)</strong> compartido por el administrador o configura tu URL y Token manualmente.
              </p>

              <div className="flex gap-2">
                <input
                  type="text"
                  value={quickCode}
                  onChange={(e) => {
                    setQuickCode(e.target.value);
                    setCodeError(null);
                  }}
                  placeholder="STC1:..."
                  className="flex-1 px-3 py-2.5 text-sm rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-sky-500"
                />
                <button
                  type="button"
                  onClick={pasteFromClipboard}
                  title="Pegar del portapapeles"
                  className="px-3 rounded-xl border border-slate-200 text-sky-600 hover:bg-sky-50 cursor-pointer"
                >
                  <ClipboardPaste className="w-4 h-4" />
                </button>
              </div>

              {codeError && <p className="text-xs font-semibold text-rose-600">{codeError}</p>}

              <button
                type="button"
                onClick={applyQuickCode}
                disabled={isBusy || !quickCode.trim()}
                className="w-full py-2.5 rounded-xl bg-sky-600 hover:bg-sky-700 disabled:opacity-50 text-white font-semibold text-sm cursor-pointer"
              >
                Aplicar código rápido
              </button>

              <button
                type="button"
                onClick={() => setShowManual(!showManual)}
                className="w-full text-xs text-sky-600 font-semibold hover:underline cursor-pointer"
              >
                {showManual
                  ? 'Ocultar configuración manual'
                  : 'Configurar URL (/exec) y API_TOKEN manualmente'}
              </button>

              {showManual && (
                <div className="space-y-2.5 pt-1">
                  <input
                    type="url"
                    value={url}
                    onChange={(e) => setUrl(e.target.value)}
                    placeholder="https://script.google.com/macros/s/.../exec"
                    className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-sky-500"
                  />
                  <input
                    type="text"
                    value={token}
                    onChange={(e) => setToken(e.target.value)}
                    placeholder="API_TOKEN (STC-...)"
                    className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-sky-500"
                  />
                  <div className="flex gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        onSaveConnection(url.trim(), token.trim());
                        onTestConnection(url.trim(), token.trim());
                      }}
                      disabled={isBusy || !url.trim().startsWith('https://') || !token.trim()}
                      className="flex-1 py-2 rounded-xl border border-slate-200 text-slate-700 text-xs font-semibold flex items-center justify-center gap-1.5 hover:bg-slate-50 cursor-pointer"
                    >
                      <Cloud className="w-3.5 h-3.5" /> Probar
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        onSaveConnection(url.trim(), token.trim());
                        setShowConnEditor(false);
                      }}
                      disabled={isBusy || !url.trim().startsWith('https://') || !token.trim()}
                      className="flex-1 py-2 rounded-xl bg-sky-600 text-white text-xs font-semibold hover:bg-sky-700 cursor-pointer"
                    >
                      Guardar
                    </button>
                  </div>
                </div>
              )}

              {isConfigured && (
                <button
                  type="button"
                  onClick={() => setShowConnEditor(false)}
                  className="w-full text-xs text-slate-500 hover:text-slate-700 pt-1 cursor-pointer"
                >
                  Volver al Login
                </button>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
