/**
 * Reads JWT claims for client-side session UX only (e.g. expiry checks).
 * This is NOT cryptographic verification: the backend remains responsible for
 * validating signatures and authorization on every request.
 */
export function decodeTokenPayload(token) {
  if (typeof token !== 'string') {
    return null;
  }
  const parts = token.split('.');
  if (parts.length !== 3 || !parts[1]) {
    return null;
  }
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    const payload = JSON.parse(atob(padded));
    return typeof payload === 'object' && payload !== null ? payload : null;
  } catch {
    return null;
  }
}

export function getTokenExpiresAt(token) {
  const payload = decodeTokenPayload(token);
  if (!payload || typeof payload.exp !== 'number' || !Number.isFinite(payload.exp)) {
    return null;
  }
  return payload.exp * 1000;
}

export function isTokenExpired(token, now = Date.now()) {
  const expiresAt = getTokenExpiresAt(token);
  if (expiresAt === null) {
    return true;
  }
  return expiresAt <= now;
}
