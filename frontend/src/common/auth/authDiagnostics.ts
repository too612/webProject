export type AuthClearReason = 'explicit' | 'http-401' | 'response-401' | 'session-check';

type AuthDiagnosticDetails = {
  path?: string;
  method?: string;
  httpStatus?: number;
  responseStatus?: number;
  authenticated?: boolean;
  success?: boolean;
  requestRevision?: number;
  currentRevision?: number;
  reason?: AuthClearReason;
};

export function logAuthDiagnostic(event: string, details: AuthDiagnosticDetails = {}) {
  const { path, method, httpStatus, responseStatus, authenticated, success,
    requestRevision, currentRevision, reason } = details;
  console.info('[AuthDiagnostic]', {
    event,
    at: new Date().toISOString(),
    path: path?.split(/[?#]/, 1)[0].replace(/^(?:https?:)?\/\/[^/]+/i, '')
      .replace(/;[^/]*/g, '').replace(/[\r\n]/g, ''),
    method,
    httpStatus,
    responseStatus: typeof responseStatus === 'number' ? responseStatus : undefined,
    authenticated,
    success,
    requestRevision,
    currentRevision,
    reason,
  });
}
