const BASE = import.meta.env.VITE_API_BASE_URL || '';

const CHANNEL_NAME = 'scrappy-auth';
const LOCK_NAME = 'scrappy-auth-refresh';
const SESSION_LOCK_PREFIX = 'scrappy-auth-session:';
const SIBLING_PROBE_TIMEOUT_MS = 150;
const WAKE_REFRESH_THRESHOLD_MS = 60_000;

const hasBroadcastChannel = typeof BroadcastChannel !== 'undefined';
const hasLocks = typeof navigator !== 'undefined'
  && navigator.locks
  && typeof navigator.locks.request === 'function';
const hasLocksQuery = hasLocks && typeof navigator.locks.query === 'function';

let channel = null;
if (hasBroadcastChannel) {
  try {
    channel = new BroadcastChannel(CHANNEL_NAME);
    channel.onmessage = event => handleBroadcastMessage(event.data);
  } catch {
    channel = null;
  }
}

const tabId = `${Date.now()}-${crypto.getRandomValues(new Uint32Array(2)).join('')}`;
const sessionLockName = `${SESSION_LOCK_PREFIX}${tabId}`;

let session = { accessToken: null, nonce: null, receivedAt: 0, expiresAt: 0 };
let identity = null;
let refreshPromise = null;
let ended = false;
let lastFailureReason = null;
let releaseSessionLock = null;
let sessionLockRequested = false;
const listeners = new Set();

function holdSessionLock() {
  if (!hasLocks || releaseSessionLock || sessionLockRequested) return;
  sessionLockRequested = true;
  navigator.locks.request(sessionLockName, () => new Promise(release => {
    releaseSessionLock = release;
  })).catch(() => { })
    .finally(() => { sessionLockRequested = false; });
}

function releaseSessionLockIfHeld() {
  if (releaseSessionLock) {
    releaseSessionLock();
    releaseSessionLock = null;
  }
}

function notify() {
  const snapshot = getSnapshot();
  listeners.forEach(fn => fn(snapshot));
}

export function subscribe(fn) {
  listeners.add(fn);
  return () => listeners.delete(fn);
}

export function getSnapshot() {
  return { authenticated: !!session.accessToken, identity, ended };
}

export function getAccessToken() {
  return session.accessToken;
}

export function getIdentity() {
  return identity;
}

export function getLastFailureReason() {
  return lastFailureReason;
}

export function isAuthenticated() {
  return !!session.accessToken;
}

export function resetSession() {
  session = { accessToken: null, nonce: null, receivedAt: 0, expiresAt: 0 };
  identity = null;
  refreshPromise = null;
  ended = false;
  lastFailureReason = null;
  releaseSessionLockIfHeld();
  notify();
}

function broadcast(msg) {
  if (!channel) return;
  try { channel.postMessage(msg); } catch { }
}

function adoptBroadcastSession(msg) {
  if (msg.receivedAt <= session.receivedAt) return;
  session = {
    accessToken: msg.accessToken,
    nonce: msg.nonce,
    receivedAt: msg.receivedAt,
    expiresAt: msg.expiresAt,
  };
  if (msg.identity !== undefined) identity = msg.identity;
  ended = false;
  lastFailureReason = null;
  holdSessionLock();
  notify();
}

function handleBroadcastMessage(msg) {
  if (!msg || typeof msg !== 'object') return;
  if (msg.type === 'session') {
    adoptBroadcastSession(msg);
  } else if (msg.type === 'ended') {
    session = { accessToken: null, nonce: null, receivedAt: Date.now(), expiresAt: 0 };
    identity = null;
    ended = true;
    lastFailureReason = msg.reason || 'ended';
    releaseSessionLockIfHeld();
    notify();
  } else if (msg.type === 'who-has-current') {
    if (session.accessToken && msg.id !== tabId) {
      broadcast({
        type: 'session',
        receivedAt: session.receivedAt,
        accessToken: session.accessToken,
        nonce: session.nonce,
        expiresAt: session.expiresAt,
        identity,
      });
    }
  }
}

function probeSiblings(timeoutMs = SIBLING_PROBE_TIMEOUT_MS) {
  return new Promise(resolve => {
    if (!channel) return resolve(false);
    let settled = false;
    const before = session.receivedAt;
    const onMessage = event => {
      const msg = event.data;
      if (msg?.type === 'session' && msg.receivedAt > before && !settled) {
        settled = true;
        channel.removeEventListener('message', onMessage);
        resolve(true);
      }
    };
    channel.addEventListener('message', onMessage);
    broadcast({ type: 'who-has-current', id: tabId });
    setTimeout(() => {
      if (settled) return;
      settled = true;
      channel.removeEventListener('message', onMessage);
      resolve(false);
    }, timeoutMs);
  });
}

async function withLock(fn) {
  if (hasLocks) {
    return navigator.locks.request(LOCK_NAME, () => fn());
  }
  return fn();
}

function adoptSession(data) {
  session = {
    accessToken: data.accessToken,
    nonce: data.csrfNonce,
    receivedAt: Date.now(),
    expiresAt: Date.now() + (Number(data.expiresIn) > 0 ? Number(data.expiresIn) * 1000 : 15 * 60 * 1000),
  };
  ended = false;
  lastFailureReason = null;
  broadcast({
    type: 'session',
    receivedAt: session.receivedAt,
    accessToken: session.accessToken,
    nonce: session.nonce,
    expiresAt: session.expiresAt,
    identity,
  });
  holdSessionLock();
  notify();
}

function endSession(reason) {
  session = { accessToken: null, nonce: null, receivedAt: Date.now(), expiresAt: 0 };
  identity = null;
  ended = true;
  lastFailureReason = reason;
  releaseSessionLockIfHeld();
  broadcast({ type: 'ended', reason });
  notify();
}

async function fetchIdentity() {
  try {
    const res = await fetch(`${BASE}/api/auth/me`, {
      headers: { Authorization: `Bearer ${session.accessToken}` },
    });
    identity = res.ok ? (await res.json()).data : null;
  } catch {
    identity = null;
  }
  notify();
}

function errorCode(body) {
  return body?.error?.code;
}

async function refreshCookieFetch(method, nonce) {
  const headers = {};
  if (nonce) headers['X-Refresh-CSRF'] = nonce;
  return fetch(`${BASE}/api/auth/refresh`, { method, credentials: 'include', headers });
}

async function callRefresh(nonce) {
  return refreshCookieFetch('POST', nonce);
}

async function attemptRefresh() {
  const hadNonce = !!session.nonce;
  let res;
  try {
    res = await callRefresh(session.nonce);
  } catch {
    return { ok: false, networkError: true };
  }

  if (res.status === 403) {
    if (hadNonce) {
      let retry;
      try {
        retry = await callRefresh(null);
      } catch {
        return { ok: false, networkError: true };
      }
      if (retry.ok) return { ok: true, data: (await retry.json()).data };
      const body = await retry.json().catch(() => ({}));
      return { ok: false, reason: errorCode(body) || 'csrf_invalido' };
    }
    const body = await res.json().catch(() => ({}));
    return { ok: false, reason: errorCode(body) || 'csrf_invalido' };
  }

  if (!res.ok) {
    const body = await res.json().catch(() => ({}));
    if (res.status !== 401 && res.status !== 403) {
      return { ok: false, transient: true, reason: errorCode(body) || `http_${res.status}` };
    }
    return { ok: false, reason: errorCode(body) || `http_${res.status}` };
  }

  return { ok: true, data: (await res.json()).data };
}

async function performRefresh() {
  const startedAt = session.receivedAt;
  return withLock(async () => {
    if (session.receivedAt > startedAt) return true;

    if (!session.accessToken && await siblingSessionLockKnown() && await probeSiblings()) {
      await adoptIdentityIfMissing();
      return true;
    }

    const result = await attemptRefresh();
    if (!result.ok) {
      if (result.networkError || result.transient) {
        lastFailureReason = result.networkError ? 'network_error' : (result.reason || 'transient');
        return false;
      }
      endSession(result.reason);
      return false;
    }

    adoptSession(result.data);
    await fetchIdentity();
    return true;
  });
}

export async function ensureFreshSession(_opts = {}) {
  if (ended) return false;
  if (!refreshPromise) {
    refreshPromise = performRefresh().finally(() => { refreshPromise = null; });
  }
  return refreshPromise;
}

async function adoptIdentityIfMissing() {
  if (session.accessToken && !identity) await fetchIdentity();
}

async function siblingSessionLockKnown() {
  if (!hasLocksQuery) return null;
  try {
    const { held = [] } = await navigator.locks.query();
    return held.some(lock => lock.name.startsWith(SESSION_LOCK_PREFIX) && lock.name !== sessionLockName);
  } catch {
    return null;
  }
}

export async function bootstrap() {
  const siblingExists = await siblingSessionLockKnown();
  if (siblingExists === false) {
    return ensureFreshSession({ reason: 'bootstrap' });
  }

  const adopted = await probeSiblings();
  if (adopted) {
    await adoptIdentityIfMissing();
    return true;
  }
  return ensureFreshSession({ reason: 'bootstrap' });
}

export async function login(username, password) {
  let res;
  try {
    res = await fetch(`${BASE}/api/auth/login`, {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username, password }),
    });
  } catch {
    return { ok: false, networkError: true };
  }
  if (!res.ok) return { ok: false };
  const { data } = await res.json();
  adoptSession(data);
  await fetchIdentity();
  return { ok: true };
}

const LOGOUT_WAIT_MS = 3000;
const beforeLogout = new Set();

export function onBeforeLogout(task) {
  beforeLogout.add(task);
  return () => { beforeLogout.delete(task); };
}

async function finishPendingWork() {
  if (beforeLogout.size === 0) return;
  let timer;
  const limit = new Promise(resolve => { timer = setTimeout(resolve, LOGOUT_WAIT_MS); });
  await Promise.race([Promise.allSettled([...beforeLogout].map(async task => task())), limit]);
  clearTimeout(timer);
}

export async function logout() {
  await finishPendingWork();
  const nonce = session.nonce;
  try {
    await refreshCookieFetch('DELETE', nonce);
  } catch {
  }
  endSession('logout');
}

if (typeof window !== 'undefined') {
  window.addEventListener('pageshow', event => {
    if (!event.persisted) return;
    probeSiblings().then(adopted => {
      if (!adopted) return ensureFreshSession({ reason: 'bfcache' });
      return adoptIdentityIfMissing();
    }).catch(() => {
    });
  });

  if (typeof document !== 'undefined' && document.addEventListener) {
    document.addEventListener('visibilitychange', () => {
      if (document.visibilityState !== 'visible') return;
      probeSiblings().then(adopted => {
        if (adopted) return adoptIdentityIfMissing();
        if (session.accessToken && Date.now() > session.expiresAt - WAKE_REFRESH_THRESHOLD_MS) {
          return ensureFreshSession({ reason: 'wake' });
        }
        return undefined;
      }).catch(() => {
      });
    });
  }
}

export const __test = {
  setSession(partial) {
    session = { ...session, ...partial };
    notify();
  },
  setIdentity(id) {
    identity = id;
    notify();
  },
  receiveBroadcast(msg) {
    handleBroadcastMessage(msg);
  },
};
