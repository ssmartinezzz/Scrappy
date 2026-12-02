export function operationKey(method, path) {
  return `${String(method).toUpperCase()} ${path}`;
}

export const DENY_LIST = [
  {
    key: operationKey('POST', '/api/auth/login'),
    reason: "Issues a new token pair and sets the refresh cookie over the caller's own live "
      + 'session.',
  },
  {
    key: operationKey('POST', '/api/auth/refresh'),
    reason: 'Not executable from here anyway: authSession.js keeps the X-Refresh-CSRF nonce '
      + 'module-private and never exports it. A live rotation also risks tripping '
      + "RefreshTokenService's reuse detection against the caller's own second tab.",
  },
  {
    key: operationKey('DELETE', '/api/auth/refresh'),
    reason: 'Same nonce requirement as POST — and it logs the caller out of their own session.',
  },
];

const DENY_KEYS = new Set(DENY_LIST.map(entry => entry.key));

export function denyReasonFor(method, path) {
  const entry = DENY_LIST.find(item => item.key === operationKey(method, path));
  return entry ? entry.reason : null;
}

export function isDenied(method, path) {
  return DENY_KEYS.has(operationKey(method, path));
}
