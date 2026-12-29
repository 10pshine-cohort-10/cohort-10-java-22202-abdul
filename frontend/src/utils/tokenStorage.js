const STORAGE_KEY = 'cms.accessToken';

// In-memory fallback used only when sessionStorage is unavailable (e.g. SSR/tests).
let memoryToken = null;

function getSessionStorage() {
  try {
    if (typeof sessionStorage !== 'undefined') {
      return sessionStorage;
    }
  } catch {
    return null;
  }
  return null;
}

export function getStoredToken() {
  const storage = getSessionStorage();
  if (storage) {
    try {
      return storage.getItem(STORAGE_KEY);
    } catch {
      return memoryToken;
    }
  }
  return memoryToken;
}

export function setStoredToken(token) {
  memoryToken = token;
  const storage = getSessionStorage();
  if (storage) {
    try {
      storage.setItem(STORAGE_KEY, token);
    } catch {
      // sessionStorage may be unavailable; memory fallback still holds the token.
    }
  }
}

export function clearStoredToken() {
  memoryToken = null;
  const storage = getSessionStorage();
  if (storage) {
    try {
      storage.removeItem(STORAGE_KEY);
    } catch {
      // Nothing else to clear when sessionStorage is unavailable.
    }
  }
}
