import { createContext, useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { installAuthInterceptor, setUnauthorizedHandler } from '../services/authInterceptor';
import { getTokenExpiresAt, isTokenExpired } from '../utils/jwt';
import { clearStoredToken, getStoredToken, setStoredToken } from '../utils/tokenStorage';

const AuthContext = createContext(undefined);

const MAX_TIMER_DELAY_MS = 2147483647;

/**
 * Schedules expiry checks for a token. When the browser timer cap is reached,
 * the remaining lifetime is recalculated and another timer is scheduled until
 * the token actually expires. Returns a cleanup function.
 */
export function scheduleTokenExpiry(token, onExpired) {
  let timerId;

  const schedule = () => {
    const expiresAt = getTokenExpiresAt(token);
    if (expiresAt === null) {
      return;
    }
    const remaining = expiresAt - Date.now();
    if (remaining <= 0) {
      onExpired();
      return;
    }
    timerId = setTimeout(schedule, Math.min(remaining, MAX_TIMER_DELAY_MS));
  };

  schedule();

  return () => {
    if (timerId !== undefined) {
      clearTimeout(timerId);
    }
  };
}

export function AuthProvider({ children }) {
  const navigate = useNavigate();
  const [token, setToken] = useState(null);
  const [isRestoring, setIsRestoring] = useState(true);

  const clearSession = useCallback(() => {
    clearStoredToken();
    setToken(null);
  }, []);

  // Restore a previously stored session only when the token is well-formed and not expired.
  useEffect(() => {
    installAuthInterceptor();
    const storedToken = getStoredToken();
    if (storedToken && !isTokenExpired(storedToken)) {
      setToken(storedToken);
    } else {
      clearStoredToken();
    }
    setIsRestoring(false);
  }, []);

  const logout = useCallback(() => {
    clearSession();
    navigate('/login', { replace: true });
  }, [clearSession, navigate]);

  // Expired/invalid tokens rejected by the backend end the local session.
  useEffect(() => {
    return setUnauthorizedHandler(() => {
      clearSession();
      navigate('/login', { replace: true });
    });
  }, [clearSession, navigate]);

  const login = useCallback((authResponse) => {
    const accessToken = authResponse?.accessToken;
    if (typeof accessToken !== 'string' || !accessToken || isTokenExpired(accessToken)) {
      clearStoredToken();
      setToken(null);
      return false;
    }
    setStoredToken(accessToken);
    setToken(accessToken);
    return true;
  }, []);

  // Proactively end the session when the active token's exp passes.
  useEffect(() => {
    if (!token) {
      return undefined;
    }
    return scheduleTokenExpiry(token, () => {
      clearSession();
      navigate('/login', { replace: true });
    });
  }, [token, clearSession, navigate]);

  const value = useMemo(
    () => ({
      token,
      isAuthenticated: Boolean(token),
      isRestoring,
      login,
      logout,
    }),
    [token, isRestoring, login, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export default AuthContext;
