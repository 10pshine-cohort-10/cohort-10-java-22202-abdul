const STORAGE_KEY = 'cms.accessToken';

// In-memory fallback used only when sessionStorage is unavailable (e.g. SSR/tests).
let memoryToken = null;
// True while a failed write/remove leaves sessionStorage different from memoryToken.
let storageOutOfSync = false;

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
  if (storage && !storageOutOfSync) {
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
      storageOutOfSync = false;
    } catch {
      storageOutOfSync = true;
    }
  }
}

export function clearStoredToken() {
  memoryToken = null;
  const storage = getSessionStorage();
  if (storage) {
    try {
      storage.removeItem(STORAGE_KEY);
      storageOutOfSync = false;
    } catch {
      storageOutOfSync = true;
    }
  }
}
