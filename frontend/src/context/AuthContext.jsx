import { createContext, useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { installAuthInterceptor, setUnauthorizedHandler } from '../services/authInterceptor';
import { getTokenExpiresAt, isTokenExpired } from '../utils/jwt';
import { clearStoredToken, getStoredToken, setStoredToken } from '../utils/tokenStorage';

const AuthContext = createContext(undefined);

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
    const expiresAt = getTokenExpiresAt(token);
    if (expiresAt === null) {
      return undefined;
    }

    const delay = expiresAt - Date.now();
    if (delay <= 0) {
      clearSession();
      navigate('/login', { replace: true });
      return undefined;
    }

    const timerId = setTimeout(() => {
      clearSession();
      navigate('/login', { replace: true });
    }, Math.min(delay, 2147483647));

    return () => clearTimeout(timerId);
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
