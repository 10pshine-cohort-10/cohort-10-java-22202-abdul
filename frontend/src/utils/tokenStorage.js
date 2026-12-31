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
  if (!storage) {
    storageOutOfSync = false;
    return { ok: true, persisted: false };
  }
  try {
    storage.setItem(STORAGE_KEY, token);
    storageOutOfSync = false;
    return { ok: true, persisted: true };
  } catch {
    storageOutOfSync = true;
    return { ok: false, persisted: false };
  }
}

/**
 * Removes the persisted token and reports whether the credential really is gone.
 * If removeItem fails, it attempts to neutralize the stored credential by
 * overwriting it with an empty value. Returns { ok: false, persisted: true }
 * when the persisted token may still be restored after a reload.
 */
export function clearStoredToken() {
  const storage = getSessionStorage();
  if (!storage) {
    memoryToken = null;
    storageOutOfSync = false;
    return { ok: true, persisted: false, storageAvailable: false };
  }

  let removed = false;
  try {
    storage.removeItem(STORAGE_KEY);
    removed = storage.getItem(STORAGE_KEY) === null;
  } catch {
    removed = false;
  }

  if (removed) {
    memoryToken = null;
    storageOutOfSync = false;
    return { ok: true, persisted: false, storageAvailable: true };
  }

  let neutralized = false;
  try {
    storage.setItem(STORAGE_KEY, '');
    neutralized = !storage.getItem(STORAGE_KEY);
  } catch {
    neutralized = false;
  }

  if (neutralized) {
    memoryToken = null;
    storageOutOfSync = false;
    return { ok: true, persisted: false, storageAvailable: true, neutralized: true };
  }

  return { ok: false, persisted: true, storageAvailable: true };
}
