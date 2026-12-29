import { createContext, useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { installAuthInterceptor, setUnauthorizedHandler } from '../services/authInterceptor';
import { getTokenExpiresAt, isTokenExpired } from '../utils/jwt';
import { clearStoredToken, getStoredToken, setStoredToken } from '../utils/tokenStorage';

const AuthContext = createContext(undefined);

const MAX_TIMER_DELAY_MS = 2147483647;

export const LOGOUT_FAILURE_MESSAGE =
  'Could not clear your saved session. You are still signed in; please try again.';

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

/**
 * Tracks pending login attempts. Starting a new attempt, cancelling an
 * attempt, or logging out invalidates earlier pending attempts so their late
 * responses cannot establish or restore a session.
 */
export function createLoginAttemptTracker() {
  let currentAttemptId = 0;

  return {
    startAttempt() {
      currentAttemptId += 1;
      return currentAttemptId;
    },
    invalidatePendingAttempts() {
      currentAttemptId += 1;
    },
    cancelAttempt(attemptId) {
      if (attemptId === currentAttemptId) {
        currentAttemptId += 1;
      }
    },
    isCurrentAttempt(attemptId) {
      return attemptId === currentAttemptId;
    },
  };
}

/**
 * Decides whether a login API response may establish a session.
 * Stale attempt responses are rejected before token validation.
 */
export function evaluateLoginAttempt(authResponse, attemptId, tracker) {
  if (!tracker.isCurrentAttempt(attemptId)) {
    return { accepted: false, stale: true, accessToken: null };
  }
  const accessToken = authResponse?.accessToken;
  if (typeof accessToken !== 'string' || !accessToken || isTokenExpired(accessToken)) {
    return { accepted: false, stale: false, accessToken: null };
  }
  return { accepted: true, stale: false, accessToken };
}

/**
 * Invalidates pending login attempts and clears the persisted token.
 * Returns { ok: false, error } instead of reporting success when the
 * persisted credential may still be restored after a reload.
 */
export function attemptLogout(tracker) {
  tracker.invalidatePendingAttempts();
  const result = clearStoredToken();
  if (!result.ok) {
    return { ok: false, error: LOGOUT_FAILURE_MESSAGE };
  }
  return { ok: true };
}

export function AuthProvider({ children }) {
  const navigate = useNavigate();
  const [token, setToken] = useState(null);
  const [isRestoring, setIsRestoring] = useState(true);
  const [logoutError, setLogoutError] = useState('');
  const trackerRef = useRef(null);
  if (trackerRef.current === null) {
    trackerRef.current = createLoginAttemptTracker();
  }
  const tracker = trackerRef.current;

  const clearSession = useCallback(() => {
    tracker.invalidatePendingAttempts();
    const result = clearStoredToken();
    if (!result.ok) {
      setLogoutError(LOGOUT_FAILURE_MESSAGE);
      return false;
    }
    setLogoutError('');
    setToken(null);
    return true;
  }, [tracker]);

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

  const startLoginAttempt = useCallback(() => tracker.startAttempt(), [tracker]);

  const cancelLoginAttempt = useCallback(
    (attemptId) => tracker.cancelAttempt(attemptId),
    [tracker],
  );

  const logout = useCallback(() => {
    const result = attemptLogout(tracker);
    if (!result.ok) {
      setLogoutError(result.error);
      return false;
    }
    setLogoutError('');
    setToken(null);
    navigate('/login', { replace: true });
    return true;
  }, [tracker, navigate]);

  // Expired/invalid tokens rejected by the backend end the local session.
  useEffect(() => {
    return setUnauthorizedHandler(() => {
      if (clearSession()) {
        navigate('/login', { replace: true });
      }
    });
  }, [clearSession, navigate]);

  const login = useCallback(
    (authResponse, attemptId) => {
      const result = evaluateLoginAttempt(authResponse, attemptId, tracker);
      if (result.stale) {
        return false;
      }
      if (!result.accepted) {
        clearStoredToken();
        setToken(null);
        return false;
      }
      setLogoutError('');
      setStoredToken(result.accessToken);
      setToken(result.accessToken);
      return true;
    },
    [tracker],
  );

  // Proactively end the session when the active token's exp passes.
  useEffect(() => {
    if (!token) {
      return undefined;
    }
    return scheduleTokenExpiry(token, () => {
      if (!clearSession()) {
        // The token is already expired, so it cannot restore authentication
        // even if storage removal failed; still leave authenticated state.
        setToken(null);
      }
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
      logoutError,
      startLoginAttempt,
      cancelLoginAttempt,
    }),
    [
      token,
      isRestoring,
      login,
      logout,
      logoutError,
      startLoginAttempt,
      cancelLoginAttempt,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export default AuthContext;
