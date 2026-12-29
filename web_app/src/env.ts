export const EMBEDDED_API_URL = (import.meta.env.VITE_GSHEET_URL || '').trim();
export const EMBEDDED_API_TOKEN = (import.meta.env.VITE_GSHEET_TOKEN || '').trim();

export const HAS_EMBEDDED_CONNECTION =
  EMBEDDED_API_URL.startsWith('https://') && EMBEDDED_API_TOKEN.length > 0;
