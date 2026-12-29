const PREFIX = 'STC1:';

export interface QuickConnectionConfig {
  url: string;
  token: string;
}

function toBase64Url(str: string): string {
  const bytes = new TextEncoder().encode(str);
  let bin = '';
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function fromBase64Url(b64url: string): string {
  let b64 = b64url.replace(/-/g, '+').replace(/_/g, '/');
  while (b64.length % 4 !== 0) b64 += '=';
  const bin = atob(b64);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return new TextDecoder().decode(bytes);
}

export function encodeConnectionCode(url: string, token: string): string {
  const u = url.trim();
  const t = token.trim();
  if (!u.startsWith('https://') || !t) {
    throw new Error('URL (/exec) o API_TOKEN inválidos.');
  }
  return `${PREFIX}${toBase64Url(`${u}\n${t}`)}`;
}

export function decodeConnectionCode(raw: string): QuickConnectionConfig | null {
  const clean = (raw || '').trim();
  if (!clean.toUpperCase().startsWith(PREFIX)) return null;
  const body = clean.slice(PREFIX.length).trim();
  if (!body) return null;
  try {
    const decoded = fromBase64Url(body);
    const lines = decoded.split('\n');
    if (lines.length < 2) return null;
    const url = lines[0].trim();
    const token = lines[1].trim();
    if (!url.startsWith('https://') || !token) return null;
    return { url, token };
  } catch {
    return null;
  }
}

export function buildMagicConnectLink(url: string, token: string): string {
  const code = encodeConnectionCode(url, token);
  const base = `${window.location.origin}${window.location.pathname}`;
  return `${base}#connect=${encodeURIComponent(code)}`;
}
