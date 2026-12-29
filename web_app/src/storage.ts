import { EMBEDDED_API_TOKEN, EMBEDDED_API_URL } from './env';
import type { AppSnapshot, UserProfile } from './types';

const KEYS = {
  API_URL: 'stc_web_api_url',
  API_TOKEN: 'stc_web_api_token',
  SESSION_TOKEN: 'stc_web_session_token',
  USER_PROFILE: 'stc_web_user_profile',
  SNAPSHOT: 'stc_web_snapshot',
  HIDE_AMOUNTS: 'stc_web_hide_amounts',
  LOCAL_READ_ONLY: 'stc_web_local_read_only',
};

export const Storage = {
  getApiUrl: () => localStorage.getItem(KEYS.API_URL) || EMBEDDED_API_URL,
  setApiUrl: (v: string) => localStorage.setItem(KEYS.API_URL, v.trim()),

  getApiToken: () => localStorage.getItem(KEYS.API_TOKEN) || EMBEDDED_API_TOKEN,
  setApiToken: (v: string) => localStorage.setItem(KEYS.API_TOKEN, v.trim()),

  getSessionToken: () => localStorage.getItem(KEYS.SESSION_TOKEN) || '',

  getSavedUser: (): UserProfile | null => {
    try {
      const raw = localStorage.getItem(KEYS.USER_PROFILE);
      return raw ? (JSON.parse(raw) as UserProfile) : null;
    } catch {
      return null;
    }
  },

  saveSession: (sessionToken: string, user: UserProfile) => {
    localStorage.setItem(KEYS.SESSION_TOKEN, sessionToken.trim());
    localStorage.setItem(KEYS.USER_PROFILE, JSON.stringify(user));
  },

  updateUserProfile: (user: UserProfile) => {
    if (localStorage.getItem(KEYS.SESSION_TOKEN)) {
      localStorage.setItem(KEYS.USER_PROFILE, JSON.stringify(user));
    }
  },

  clearSession: () => {
    localStorage.removeItem(KEYS.SESSION_TOKEN);
    localStorage.removeItem(KEYS.USER_PROFILE);
    localStorage.removeItem(KEYS.SNAPSHOT);
  },

  loadSnapshot: (): AppSnapshot => {
    try {
      const raw = localStorage.getItem(KEYS.SNAPSHOT);
      if (raw) return JSON.parse(raw) as AppSnapshot;
    } catch {
      // ignore corrupt cache
    }
    return { compras: [], cuotas: [], diccionarios: [], meta: null, user: null, lastSyncMillis: 0 };
  },

  saveSnapshot: (snap: AppSnapshot) => {
    try {
      localStorage.setItem(KEYS.SNAPSHOT, JSON.stringify(snap));
    } catch {
      // ignore storage quota errors
    }
  },

  isHideAmounts: () => localStorage.getItem(KEYS.HIDE_AMOUNTS) === 'true',
  setHideAmounts: (v: boolean) => localStorage.setItem(KEYS.HIDE_AMOUNTS, v ? 'true' : 'false'),

  isLocalReadOnly: () => localStorage.getItem(KEYS.LOCAL_READ_ONLY) === 'true',
  setLocalReadOnly: (v: boolean) => localStorage.setItem(KEYS.LOCAL_READ_ONLY, v ? 'true' : 'false'),
};
