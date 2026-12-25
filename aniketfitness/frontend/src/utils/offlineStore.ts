/**
 * Offline-first cache (localStorage snapshots) + durable IndexedDB mutation queue
 * with automatic FIFO sync on reconnect (works on Android Chrome, desktop, and iOS Safari).
 */

const DB_NAME = "aniketfitness-offline-db";
const DB_VERSION = 1;
const STORE_QUEUE = "pending_mutations";

export const SNAPSHOT_KEYS = {
  SESSION: "af_offline_session_v1",
  CLIENT_DASHBOARD: "af_offline_client_dashboard_v1",
  TRAINER_DASHBOARD: "af_offline_trainer_dashboard_v1",
} as const;

export type QueuedMutation = {
  id: string;
  url: string;
  method: "POST" | "PUT" | "DELETE";
  body?: unknown;
  label: string;
  createdAt: number;
};

type QueueListener = (count: number, syncing: boolean) => void;

const listeners = new Set<QueueListener>();
let activeSync = false;
let currentCount = 0;

function emit() {
  for (const fn of listeners) {
    try {
      fn(currentCount, activeSync);
    } catch {
      // Ignore listener errors
    }
  }
}

export function onOfflineQueueChange(listener: QueueListener): () => void {
  listeners.add(listener);
  listener(currentCount, activeSync);
  void refreshPendingCount();
  return () => {
    listeners.delete(listener);
  };
}

export function saveSnapshot(key: string, data: unknown): void {
  try {
    window.localStorage.setItem(key, JSON.stringify({ data, savedAt: Date.now() }));
  } catch {
    // Ignore quota / privacy mode errors
  }
}

export function loadSnapshot<T>(key: string): T | null {
  try {
    const raw = window.localStorage.getItem(key);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as { data?: T };
    return parsed?.data ?? null;
  } catch {
    return null;
  }
}

export function clearSnapshot(key: string): void {
  try {
    window.localStorage.removeItem(key);
  } catch {
    // Ignore storage errors
  }
}

function openDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    if (typeof indexedDB === "undefined") {
      reject(new Error("IndexedDB unavailable"));
      return;
    }
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE_QUEUE)) {
        db.createObjectStore(STORE_QUEUE, { keyPath: "id" });
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error || new Error("Could not open IndexedDB"));
  });
}

export async function listPendingMutations(): Promise<QueuedMutation[]> {
  try {
    const db = await openDb();
    return await new Promise<QueuedMutation[]>((resolve, reject) => {
      const tx = db.transaction(STORE_QUEUE, "readonly");
      const store = tx.objectStore(STORE_QUEUE);
      const req = store.getAll();
      req.onsuccess = () => {
        const list = (req.result as QueuedMutation[]) || [];
        list.sort((a, b) => a.createdAt - b.createdAt);
        resolve(list);
      };
      req.onerror = () => reject(req.error);
    });
  } catch {
    return [];
  }
}

export async function refreshPendingCount(): Promise<number> {
  const list = await listPendingMutations();
  currentCount = list.length;
  emit();
  return currentCount;
}

export async function enqueueMutation(input: {
  url: string;
  method?: "POST" | "PUT" | "DELETE";
  body?: unknown;
  label?: string;
}): Promise<QueuedMutation> {
  const item: QueuedMutation = {
    id: `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`,
    url: input.url,
    method: input.method || "POST",
    body: input.body,
    label: input.label || "Update",
    createdAt: Date.now(),
  };
  try {
    const db = await openDb();
    await new Promise<void>((resolve, reject) => {
      const tx = db.transaction(STORE_QUEUE, "readwrite");
      const store = tx.objectStore(STORE_QUEUE);
      const req = store.put(item);
      req.onsuccess = () => resolve();
      req.onerror = () => reject(req.error);
    });
    currentCount += 1;
    emit();
  } catch {
    // Best-effort fallback if IndexedDB is blocked
  }

  // Register Background Sync if supported by browser
  if ("serviceWorker" in navigator) {
    navigator.serviceWorker.ready
      .then((reg) => {
        const syncReg = reg as ServiceWorkerRegistration & {
          sync?: { register: (tag: string) => Promise<void> };
        };
        return syncReg.sync?.register("aniketfitness-sync");
      })
      .catch(() => {
        // Fallback relies on window "online" event
      });
  }
  return item;
}

async function deleteMutation(id: string): Promise<void> {
  try {
    const db = await openDb();
    await new Promise<void>((resolve, reject) => {
      const tx = db.transaction(STORE_QUEUE, "readwrite");
      const store = tx.objectStore(STORE_QUEUE);
      const req = store.delete(id);
      req.onsuccess = () => resolve();
      req.onerror = () => reject(req.error);
    });
  } catch {
    // Ignore delete failure
  }
}

export async function clearAllOfflineData(): Promise<void> {
  clearSnapshot(SNAPSHOT_KEYS.SESSION);
  clearSnapshot(SNAPSHOT_KEYS.CLIENT_DASHBOARD);
  clearSnapshot(SNAPSHOT_KEYS.TRAINER_DASHBOARD);
  try {
    const db = await openDb();
    await new Promise<void>((resolve) => {
      const tx = db.transaction(STORE_QUEUE, "readwrite");
      tx.objectStore(STORE_QUEUE).clear();
      tx.oncomplete = () => resolve();
      tx.onerror = () => resolve();
    });
  } catch {
    // Ignore DB clear error
  }
  currentCount = 0;
  activeSync = false;
  emit();
}

export function isNetworkError(err: unknown): boolean {
  if (!navigator.onLine) return true;
  if (err instanceof TypeError) return true;
  if (err instanceof Error && /failed to fetch|network|load failed/i.test(err.message)) {
    return true;
  }
  return false;
}

/**
 * Flushes queued offline requests in FIFO order with a fresh CSRF token.
 * Removes items on 2xx or non-retryable 4xx (except 401/403/429).
 * Stops on network/5xx errors so order is preserved.
 */
export async function flushOfflineQueue(): Promise<{ synced: number; failed: number; remaining: number }> {
  if (activeSync || !navigator.onLine) {
    return { synced: 0, failed: 0, remaining: currentCount };
  }

  const queue = await listPendingMutations();
  if (queue.length === 0) {
    currentCount = 0;
    emit();
    return { synced: 0, failed: 0, remaining: 0 };
  }

  activeSync = true;
  emit();

  let synced = 0;
  let failed = 0;
  try {
    const csrfRes = await fetch("/auth/csrf-token", { credentials: "same-origin" });
    if (!csrfRes.ok) {
      return { synced: 0, failed: 0, remaining: queue.length };
    }
    const csrf = (await csrfRes.json()) as { token?: string };
    if (!csrf.token) {
      return { synced: 0, failed: 0, remaining: queue.length };
    }

    for (const item of queue) {
      try {
        const res = await fetch(item.url, {
          method: item.method,
          credentials: "same-origin",
          headers: {
            "Content-Type": "application/json",
            "X-CSRF-TOKEN": csrf.token,
          },
          body: item.body !== undefined ? JSON.stringify(item.body) : undefined,
        });
        if (res.ok) {
          await deleteMutation(item.id);
          synced++;
        } else if (res.status === 401 || res.status === 403 || res.status === 429 || res.status >= 500) {
          // Keep in queue for retry later (session/rate-limit/server issue)
          break;
        } else {
          // Permanent 4xx (e.g. already submitted 409, invalid input 400) — drop so queue doesn't stall
          await deleteMutation(item.id);
          failed++;
        }
      } catch {
        // Network dropped mid-sync — keep remaining items intact
        break;
      }
    }
  } catch {
    // Still unreachable
  } finally {
    activeSync = false;
  }
  const remaining = await refreshPendingCount();
  return { synced, failed, remaining };
}
