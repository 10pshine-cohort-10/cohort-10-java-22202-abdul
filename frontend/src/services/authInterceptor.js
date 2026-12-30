import api from './api';
import {
  assertAllowedApiRequest,
  isTokenEligiblePath,
  validateApiBaseUrl,
} from '../utils/apiDestination';
import { clearStoredToken, getStoredToken } from '../utils/tokenStorage';

let isInstalled = false;
let unauthorizedHandler = null;

function getBearerTokenFromHeaders(headers) {
  if (!headers) {
    return null;
  }
  let authorization;
  if (typeof headers.get === 'function') {
    authorization = headers.get('Authorization');
  } else {
    authorization =
      headers.Authorization ??
      headers.authorization ??
      headers.AUTHORIZATION;
  }
  if (typeof authorization !== 'string') {
    return null;
  }
  const match = authorization.match(/^Bearer\s+(.+)$/i);
  return match ? match[1] : null;
}

/**
 * Adds authentication handling to the existing shared Axios instance:
 * - blocks requests to unapproved destinations/paths before any network call
 * - attaches "Authorization: Bearer <token>" only to eligible API paths
 * - clears the session and notifies listeners on 401 from protected endpoints
 */
export function installAuthInterceptor() {
  if (isInstalled) {
    return;
  }
  isInstalled = true;

  api.interceptors.request.use((config) => {
    let approvedBaseURL;
    try {
      approvedBaseURL = validateApiBaseUrl(api.defaults.baseURL ?? '/api');
    } catch {
      return Promise.reject(new Error('Blocked API request: unapproved API destination.'));
    }

    let requestBaseURL;
    try {
      requestBaseURL = validateApiBaseUrl(config.baseURL ?? approvedBaseURL);
    } catch {
      return Promise.reject(new Error('Blocked API request: unapproved API destination.'));
    }
    if (requestBaseURL !== approvedBaseURL) {
      return Promise.reject(new Error('Blocked API request: unapproved API destination.'));
    }

    let destination;
    try {
      destination = assertAllowedApiRequest(config.url ?? '', approvedBaseURL);
    } catch (error) {
      return Promise.reject(error);
    }

    if (!isTokenEligiblePath(destination.pathname)) {
      return config;
    }

    const token = getStoredToken();
    if (!token) {
      return config;
    }

    if (config.headers && typeof config.headers.set === 'function') {
      config.headers.set('Authorization', `Bearer ${token}`);
    } else {
      config.headers = { ...(config.headers ?? {}), Authorization: `Bearer ${token}` };
    }
    return config;
  });

  api.interceptors.response.use(
    (response) => response,
    (error) => {
      const status = error?.response?.status;
      const requestUrl = error?.config?.url ?? '';
      const isAuthEndpoint = requestUrl.includes('/auth/');

      if (status === 401 && !isAuthEndpoint) {
        const failedToken = getBearerTokenFromHeaders(error?.config?.headers);
        const activeToken = getStoredToken();
        if (failedToken === activeToken) {
          clearStoredToken();
          unauthorizedHandler?.();
        }
      }
      return Promise.reject(error);
    },
  );
}

/**
 * Registers the callback invoked when a protected request returns 401.
 * Returns an unsubscribe function.
 */
export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = typeof handler === 'function' ? handler : null;
  return () => {
    if (unauthorizedHandler === handler) {
      unauthorizedHandler = null;
    }
  };
}
