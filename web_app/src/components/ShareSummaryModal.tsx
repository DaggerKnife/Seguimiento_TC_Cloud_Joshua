import { useEffect, useState } from 'react';
import { Copy, Download, Loader2, Share2, X } from 'lucide-react';
import { generateSummaryPng, type SummaryImageResult } from '../summaryImage';
import type { Cuota, GlobalFilter, UserProfile } from '../types';

interface Props {
  filteredCuotas: Cuota[];
  filter: GlobalFilter;
  currentUser: UserProfile;
  onClose: () => void;
  onNotify: (msg: string) => void;
}

export function ShareSummaryModal({
  filteredCuotas,
  filter,
  currentUser,
  onClose,
  onNotify,
}: Props) {
  const [result, setResult] = useState<SummaryImageResult | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [isSharing, setIsSharing] = useState(false);

  useEffect(() => {
    let cancelled = false;
    generateSummaryPng(filteredCuotas, filter, currentUser)
      .then((res) => {
        if (!cancelled) setResult(res);
      })
      .catch((e) => {
        if (!cancelled) setError(e instanceof Error ? e.message : String(e));
      });
    return () => {
      cancelled = true;
    };
  }, [filteredCuotas, filter, currentUser]);

  const downloadPng = () => {
    if (!result) return;
    const a = document.createElement('a');
    a.href = result.dataUrl;
    a.download = result.fileName;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    onNotify(`Imagen descargada: ${result.fileName}`);
  };

  const copyImageToClipboard = async (): Promise<boolean> => {
    if (!result) return false;
    try {
      if (typeof ClipboardItem !== 'undefined' && navigator.clipboard?.write) {
        await navigator.clipboard.write([new ClipboardItem({ 'image/png': result.blob })]);
        return true;
      }
    } catch {
      // Fallback below
    }
    return false;
  };

  const handleCopy = async () => {
    const ok = await copyImageToClipboard();
    if (ok) {
      onNotify('Imagen copiada. Pégala directo en WhatsApp Web (Ctrl+V).');
    } else {
      downloadPng();
      onNotify('Tu navegador no permite copiar PNG directo; se descargó el archivo.');
    }
  };

  const handleShareWhatsApp = async () => {
    if (!result) return;
    setIsSharing(true);
    try {
      const file = new File([result.blob], result.fileName, { type: 'image/png' });
      const nav = navigator as Navigator & {
        canShare?: (data: ShareData) => boolean;
      };
      if (typeof nav.share === 'function' && (!nav.canShare || nav.canShare({ files: [file] }))) {
        await nav.share({
          files: [file],
          title: 'Resumen Seguimiento TC',
          text: result.caption,
        });
        onNotify('Resumen compartido.');
        return;
      }
      // Desktop fallback: copy to clipboard + download
      const copied = await copyImageToClipboard();
      downloadPng();
      if (copied) {
        onNotify('Imagen copiada y descargada. Pégala en WhatsApp Web con Ctrl+V.');
      } else {
        onNotify('Imagen descargada. Adjúntala en WhatsApp.');
      }
    } catch (e) {
      const msg = e instanceof Error ? e.message : '';
      if (!/abort|cancel/i.test(msg)) {
        onNotify('No se pudo abrir compartir; puedes descargar o copiar la imagen.');
      }
    } finally {
      setIsSharing(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-xs flex items-end sm:items-center justify-center p-0 sm:p-4">
      <div className="bg-white w-full sm:max-w-xl max-h-[92vh] rounded-t-3xl sm:rounded-3xl flex flex-col overflow-hidden shadow-2xl">
        <div className="px-5 py-4 border-b border-slate-100 flex items-center justify-between">
          <div>
            <h3 className="font-bold text-slate-900 text-base">Vista Previa del Resumen</h3>
            <p className="text-[11px] text-slate-500">
              Generado según tus filtros activos • Listo para WhatsApp
            </p>
          </div>
          <button
            onClick={onClose}
            className="p-1.5 rounded-xl text-slate-400 hover:bg-slate-100 cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="p-4 overflow-y-auto flex-1 bg-slate-100 flex flex-col items-center">
          {error ? (
            <div className="p-4 rounded-2xl bg-rose-50 border border-rose-200 text-xs font-semibold text-rose-700">
              Error al generar la imagen: {error}
            </div>
          ) : !result ? (
            <div className="py-16 flex flex-col items-center gap-2 text-slate-500 text-xs font-semibold">
              <Loader2 className="w-6 h-6 animate-spin text-sky-600" />
              Generando imagen HD...
            </div>
          ) : (
            <img
              src={result.dataUrl}
              alt="Vista previa resumen WhatsApp"
              className="w-full max-w-md rounded-2xl shadow-lg border border-slate-200"
            />
          )}
        </div>

        <div className="px-4 py-3.5 border-t border-slate-200 bg-white space-y-2">
          <button
            onClick={handleShareWhatsApp}
            disabled={!result || isSharing}
            className="w-full py-2.5 px-4 rounded-xl bg-emerald-600 hover:bg-emerald-700 disabled:opacity-50 text-white text-xs font-bold inline-flex items-center justify-center gap-2 shadow-sm cursor-pointer"
          >
            <Share2 className="w-4 h-4" />
            {isSharing ? 'Abriendo compartir...' : 'Compartir por WhatsApp'}
          </button>
          <div className="grid grid-cols-2 gap-2">
            <button
              onClick={handleCopy}
              disabled={!result}
              className="py-2 px-3 rounded-xl border border-slate-200 bg-slate-50 hover:bg-slate-100 disabled:opacity-50 text-slate-700 text-xs font-semibold inline-flex items-center justify-center gap-1.5 cursor-pointer"
            >
              <Copy className="w-3.5 h-3.5" /> Copiar Imagen
            </button>
            <button
              onClick={downloadPng}
              disabled={!result}
              className="py-2 px-3 rounded-xl border border-slate-200 bg-slate-50 hover:bg-slate-100 disabled:opacity-50 text-slate-700 text-xs font-semibold inline-flex items-center justify-center gap-1.5 cursor-pointer"
            >
              <Download className="w-3.5 h-3.5" /> Descargar PNG
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
