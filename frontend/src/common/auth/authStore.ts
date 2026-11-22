import { create } from 'zustand';
import type { ServiceAccess, UserType } from './authModel';
import { logAuthDiagnostic, type AuthClearReason } from './authDiagnostics';

type AuthStore = {
  authRevision: number;
  authInvalidated: boolean;
  isAuthenticated: boolean;
  user: UserType | null;
  token: string | null;
  setAuth: (user: UserType, token?: string | null) => void;
  setServiceAccess: (serviceAccess: ServiceAccess, expectedRevision: number) => void;
  clearAuth: (expectedRevision?: number, reason?: AuthClearReason) => void;
};

const loadInitial = (): Pick<AuthStore, 'isAuthenticated' | 'user' | 'token'> => {
  try {
    const raw = sessionStorage.getItem('authStore');
    if (!raw) {
      logAuthDiagnostic('storage-empty');
      return { isAuthenticated: false, user: null, token: null };
    }
    const parsed = JSON.parse(raw) as Pick<AuthStore, 'isAuthenticated' | 'user' | 'token'>;
    logAuthDiagnostic('storage-restored', { authenticated: !!parsed.isAuthenticated });
    return {
      isAuthenticated: !!parsed.isAuthenticated,
      user: parsed.user ?? null,
      token: parsed.token ?? null,
    };
  } catch {
    logAuthDiagnostic('storage-restore-failed');
    return { isAuthenticated: false, user: null, token: null };
  }
};

const persist = (state: Pick<AuthStore, 'isAuthenticated' | 'user' | 'token'>) => {
  sessionStorage.setItem('authStore', JSON.stringify(state));
};

export const useAuthStore = create<AuthStore>((set) => ({
  ...loadInitial(),
  authRevision: 0,
  authInvalidated: false,
  setAuth: (user, token = null) =>
    set((state) => {
      const next = { isAuthenticated: true, user, token };
      persist(next);
      if (token) {
        localStorage.setItem('authToken', token);
      } else {
        localStorage.removeItem('authToken');
      }
      logAuthDiagnostic('auth-set', { authenticated: true, currentRevision: state.authRevision + 1 });
      return { ...next, authInvalidated: false, authRevision: state.authRevision + 1 };
    }),
  setServiceAccess: (serviceAccess, expectedRevision) =>
    set((state) => {
      if (state.authRevision !== expectedRevision || !state.user) return state;
      const next = { isAuthenticated: state.isAuthenticated, user: { ...state.user, serviceAccess }, token: state.token };
      persist(next);
      return next;
    }),
  clearAuth: (expectedRevision, reason = 'explicit') =>
    set((state) => {
      if (expectedRevision !== undefined && expectedRevision !== state.authRevision) {
        logAuthDiagnostic('auth-clear-ignored', {
          reason, requestRevision: expectedRevision, currentRevision: state.authRevision,
          authenticated: state.isAuthenticated,
        });
        return state;
      }
      const next = { isAuthenticated: false, user: null, token: null };
      persist(next);
      localStorage.removeItem('authToken');
      localStorage.removeItem('currentUser');
      logAuthDiagnostic('auth-cleared', {
        reason, requestRevision: expectedRevision, currentRevision: state.authRevision + 1,
        authenticated: false,
      });
      return {
        ...next,
        authInvalidated: reason !== 'explicit' && (state.isAuthenticated || state.authInvalidated),
        authRevision: state.authRevision + 1,
      };
    }),
}));
