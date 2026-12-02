export class FakeBroadcastChannel {
  static registry = new Map();

  constructor(name) {
    this.name = name;
    this.onmessage = null;
    this._listeners = new Set();
    if (!FakeBroadcastChannel.registry.has(name)) {
      FakeBroadcastChannel.registry.set(name, new Set());
    }
    FakeBroadcastChannel.registry.get(name).add(this);
  }

  postMessage(data) {
    const peers = FakeBroadcastChannel.registry.get(this.name) || new Set();
    for (const peer of peers) {
      if (peer === this) continue;
      queueMicrotask(() => {
        const event = { data };
        peer.onmessage?.(event);
        peer._listeners.forEach(fn => fn(event));
      });
    }
  }

  addEventListener(type, fn) {
    if (type === 'message') this._listeners.add(fn);
  }

  removeEventListener(type, fn) {
    if (type === 'message') this._listeners.delete(fn);
  }

  close() {
    FakeBroadcastChannel.registry.get(this.name)?.delete(this);
  }

  static resetRegistry() {
    FakeBroadcastChannel.registry.clear();
  }
}

export function makeFakeLocks() {
  const byName = new Map();
  let nextClientId = 0;

  function entryFor(name) {
    if (!byName.has(name)) byName.set(name, { queue: Promise.resolve(), held: [] });
    return byName.get(name);
  }

  return {
    request(name, optionsOrCallback, maybeCallback) {
      const callback = typeof optionsOrCallback === 'function' ? optionsOrCallback : maybeCallback;
      const entry = entryFor(name);
      const lockInfo = { name, mode: 'exclusive', clientId: `fake-client-${++nextClientId}` };
      const run = async () => {
        entry.held.push(lockInfo);
        try {
          return await callback({ name: lockInfo.name, mode: lockInfo.mode });
        } finally {
          const idx = entry.held.indexOf(lockInfo);
          if (idx !== -1) entry.held.splice(idx, 1);
        }
      };
      const result = entry.queue.then(run, run);
      entry.queue = result.then(() => {}, () => {});
      return result;
    },
    async query() {
      const held = [];
      for (const entry of byName.values()) held.push(...entry.held);
      return { held, pending: [] };
    },
  };
}

export function installFakeCoordinationPrimitives() {
  FakeBroadcastChannel.resetRegistry();
  globalThis.BroadcastChannel = FakeBroadcastChannel;
  if (!globalThis.navigator) globalThis.navigator = {};
  globalThis.navigator.locks = makeFakeLocks();
}

export function uninstallCoordinationPrimitives() {
  delete globalThis.BroadcastChannel;
  if (globalThis.navigator) delete globalThis.navigator.locks;
}
