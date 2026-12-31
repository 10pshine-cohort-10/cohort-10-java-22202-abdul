export const API_PATH_PREFIX = '/api';

const ALLOWED_PROTOCOLS = new Set(['http:', 'https:']);
const PLACEHOLDER_ORIGIN = 'http://cms.local';
const ALLOWED_API_ROOTS = ['/api/auth', '/api/users', '/api/contacts', '/api/health'];
const TOKEN_API_ROOTS = ['/api/users', '/api/contacts'];

function stripTrailingSlash(pathname) {
  return pathname.replace(/\/+$/, '') || '/';
}

function matchesRoot(root, pathname) {
  return pathname === root || pathname.startsWith(`${root}/`);
}

/**
 * Validates the configured API destination: /api path only, http(s) only, no
 * credentials/query/hash, no protocol-relative URLs. Returns the normalized
 * base URL (either "/api" or "<origin>/api").
 */
export function validateApiBaseUrl(rawBaseUrl) {
  if (typeof rawBaseUrl !== 'string' || rawBaseUrl.trim() === '') {
    throw new Error('VITE_API_BASE_URL must be a non-empty URL or /api path.');
  }
  const value = rawBaseUrl.trim();

  if (value.startsWith('//')) {
    throw new Error('VITE_API_BASE_URL must not be a protocol-relative URL.');
  }

  if (value.startsWith('/')) {
    if (value.includes('\\') || /[\u0000-\u001f\u007f]/.test(value)) {
      throw new Error('VITE_API_BASE_URL is not a valid API path.');
    }
    let parsed;
    try {
      parsed = new URL(value, PLACEHOLDER_ORIGIN);
    } catch {
      throw new Error('VITE_API_BASE_URL is not a valid API path.');
    }
    if (parsed.search || parsed.hash) {
      throw new Error('VITE_API_BASE_URL must not include a query string or hash.');
    }
    if (parsed.pathname !== API_PATH_PREFIX && parsed.pathname !== `${API_PATH_PREFIX}/`) {
      throw new Error('VITE_API_BASE_URL path must be /api.');
    }
    return API_PATH_PREFIX;
  }

  let parsed;
  try {
    parsed = new URL(value);
  } catch {
    throw new Error('VITE_API_BASE_URL must be a valid http(s) URL or /api.');
  }
  if (!ALLOWED_PROTOCOLS.has(parsed.protocol)) {
    throw new Error('VITE_API_BASE_URL must use http or https.');
  }
  if (parsed.username || parsed.password) {
    throw new Error('VITE_API_BASE_URL must not include credentials.');
  }
  if (parsed.search || parsed.hash) {
    throw new Error('VITE_API_BASE_URL must not include a query string or hash.');
  }
  if (parsed.pathname !== API_PATH_PREFIX && parsed.pathname !== `${API_PATH_PREFIX}/`) {
    throw new Error('VITE_API_BASE_URL path must be /api.');
  }
  return `${parsed.origin}${API_PATH_PREFIX}`;
}

/**
 * Only requests under the approved /api roots may leave the client.
 * Relative request paths only; absolute URLs, protocol-relative URLs and path
 * traversal are rejected before any network call.
 */
export function assertAllowedApiRequest(requestUrl, baseURL) {
  const normalizedBase = validateApiBaseUrl(baseURL);

  if (typeof requestUrl !== 'string' || requestUrl.trim() === '') {
    throw new Error('Blocked API request: missing request path.');
  }
  const url = requestUrl.trim();

  if (
    url.startsWith('//') ||
    /^[a-zA-Z][a-zA-Z0-9+.-]*:/.test(url) ||
    url.includes('\\') ||
    /[\r\n]/.test(url)
  ) {
    throw new Error('Blocked API request: only relative paths on the configured API are allowed.');
  }

  const basePath = stripTrailingSlash(new URL(normalizedBase, PLACEHOLDER_ORIGIN).pathname);
  if (basePath !== API_PATH_PREFIX) {
    throw new Error('Blocked API request: API base path must be /api.');
  }

  const combined = `${basePath}/${url.replace(/^\/+/, '')}`;
  let resolved;
  try {
    resolved = new URL(combined, PLACEHOLDER_ORIGIN);
  } catch {
    throw new Error('Blocked API request: invalid request path.');
  }

  let decodedPath;
  try {
    decodedPath = decodeURIComponent(resolved.pathname);
  } catch {
    throw new Error('Blocked API request: invalid path encoding.');
  }
  if (decodedPath.split('/').some((segment) => segment === '.' || segment === '..')) {
    throw new Error('Blocked API request: path traversal is not allowed.');
  }

  const pathname = stripTrailingSlash(resolved.pathname);
  if (!ALLOWED_API_ROOTS.some((root) => matchesRoot(root, pathname))) {
    throw new Error('Blocked API request: path is not an approved API endpoint.');
  }

  return { pathname, decodedPath };
}

/**
 * Bearer tokens are only attached to protected API roots. Public auth and
 * health endpoints never receive the header.
 */
export function isTokenEligiblePath(pathname) {
  return TOKEN_API_ROOTS.some((root) => matchesRoot(root, pathname));
}
