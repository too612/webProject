import { useEffect, useState, type ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuthStore } from '../common/auth/authStore';
import { authApi, getServiceAccess } from '../common/auth/authApi';
import { getApiErrorMessage } from '../common/api/apiError';
import { logAuthDiagnostic } from '../common/auth/authDiagnostics';
import type { ServiceName } from '../common/auth/authModel';

type ProtectedRouteProps = {
    children: ReactNode;
    service?: ServiceName;
};

export default function ProtectedRoute({ children, service }: ProtectedRouteProps) {
    const isAuthenticated = useAuthStore((auth) => auth.isAuthenticated);
    const clearAuth = useAuthStore((auth) => auth.clearAuth);
    const authRevision = useAuthStore((auth) => auth.authRevision);
    const location = useLocation();
    const [verifiedRevision, setVerifiedRevision] = useState<number | null>(null);
    const [sessionError, setSessionError] = useState('');
    const [retryCount, setRetryCount] = useState(0);
    const [serviceAllowed, setServiceAllowed] = useState(false);

    useEffect(() => {
        let active = true;
        setSessionError('');
        setVerifiedRevision(null);

        if (!isAuthenticated) {
            logAuthDiagnostic('protected-route-login-required', { currentRevision: authRevision });
            return () => {
                active = false;
            };
        }

        authApi.checkSession().then((session) => {
            if (!active || useAuthStore.getState().authRevision !== authRevision) return;
            if (!session.authenticated) {
                clearAuth(authRevision, 'session-check');
                return;
            }
            if (service) {
                const access = getServiceAccess(session);
                useAuthStore.getState().setServiceAccess(access, authRevision);
                setServiceAllowed(access[service]);
            }
            setVerifiedRevision(authRevision);
        }).catch((error: unknown) => {
            if (!active || useAuthStore.getState().authRevision !== authRevision) return;
            logAuthDiagnostic('session-check-failed', { currentRevision: authRevision });
            setSessionError(getApiErrorMessage(error, '로그인 상태를 확인하지 못했습니다. 다시 시도해 주세요.'));
        });

        return () => {
            active = false;
        };
    }, [isAuthenticated, authRevision, clearAuth, retryCount, service]);

    if (!isAuthenticated) {
        return <Navigate to="/auth/login" replace state={{ from: location.pathname + location.search + location.hash }} />;
    }

    if (sessionError) {
        return (
            <div className="flex min-h-48 flex-col items-center justify-center gap-3 text-sm text-slate-500">
                <p role="alert">{sessionError}</p>
                <button type="button" className="rounded border px-4 py-2" onClick={() => {
                    setSessionError('');
                    setRetryCount((count) => count + 1);
                }}>
                    다시 시도
                </button>
            </div>
        );
    }

    if (verifiedRevision !== authRevision) {
        return (
            <div className="flex min-h-48 items-center justify-center text-sm text-slate-500" role="status">
                로그인 상태를 확인하고 있습니다...
            </div>
        );
    }

    if (service && !serviceAllowed) {
        return <div role="alert" className="p-8 text-center text-sm text-slate-500">이 서비스에 접근할 권한이 없습니다.</div>;
    }

    return <>{children}</>;
}
