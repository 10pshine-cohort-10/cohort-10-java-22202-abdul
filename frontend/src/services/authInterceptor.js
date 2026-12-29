import api from './api';
import { clearStoredToken, getStoredToken } from '../utils/tokenStorage';

let isInstalled = false;
let unauthorizedHandler = null;

/**
 * Adds authentication handling to the existing shared Axios instance without
 * modifying api.js:
 * - attaches "Authorization: Bearer <token>" when a session token exists
 * - clears the session and notifies listeners on 401 from protected endpoints
 */
export function installAuthInterceptor() {
  if (isInstalled) {
    return;
  }
  isInstalled = true;

  api.interceptors.request.use((config) => {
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
        clearStoredToken();
        unauthorizedHandler?.();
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
