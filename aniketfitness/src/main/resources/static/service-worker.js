const STATIC_CACHE = 'aniketfitness-static-v10';
const WORKOUT_IMG_CACHE = 'aniketfitness-workouts-v1';
const CDN_CACHE = 'aniketfitness-cdn-v1';

const PRECACHE_ASSETS = [
  '/',
  '/index.html',
  '/manifest.json',
  '/assets/icons/apple-touch-icon.png',
  '/assets/icons/icon-192.png',
  '/assets/icons/icon-512.png',
  '/assets/icons/af-logo.svg'
];

const PRECACHE_WORKOUTS = [
  '/workouts/barbell-bench-press.jpg',
  '/workouts/barbell-squat.jpg',
  '/workouts/bicep-curl.jpg',
  '/workouts/dumbbell-shoulder-press.jpg',
  '/workouts/flat-dumbbell-press.jpg',
  '/workouts/incline-dumbbell-press.jpg',
  '/workouts/lat-pulldown.jpg',
  '/workouts/lateral-raises.jpg',
  '/workouts/leg-press.jpg',
  '/workouts/seated-cable-row.jpg',
  '/workouts/tricep-pushdown.jpg'
];

const CDN_HOSTS = new Set([
  'fonts.googleapis.com',
  'fonts.gstatic.com'
]);

self.addEventListener('install', (event) => {
  event.waitUntil(
    Promise.all([
      caches.open(STATIC_CACHE).then((cache) =>
        Promise.all(PRECACHE_ASSETS.map((url) => cache.add(url).catch(() => {})))
      ),
      caches.open(WORKOUT_IMG_CACHE).then((cache) =>
        Promise.all(PRECACHE_WORKOUTS.map((url) => cache.add(url).catch(() => {})))
      )
    ])
  );
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  const validCaches = new Set([STATIC_CACHE, WORKOUT_IMG_CACHE, CDN_CACHE]);
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => !validCaches.has(k)).map((k) => caches.delete(k)))
    )
  );
  self.clients.claim();
});

function cacheFirst(request, cacheName) {
  return caches.open(cacheName).then((cache) =>
    cache.match(request).then((cached) => {
      if (cached) return cached;
      return fetch(request).then((response) => {
        if (response && response.ok) {
          cache.put(request, response.clone());
        }
        return response;
      });
    })
  );
}

function staleWhileRevalidate(request, cacheName) {
  return caches.open(cacheName).then((cache) =>
    cache.match(request).then((cached) => {
      const networkFetch = fetch(request)
        .then((response) => {
          if (response && (response.ok || response.type === 'opaque')) {
            cache.put(request, response.clone());
          }
          return response;
        })
        .catch(() => cached);

      return cached || networkFetch;
    })
  );
}

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;

  const url = new URL(event.request.url);

  // Never intercept private API, auth, or OAuth2 endpoints
  if (
    url.pathname.startsWith('/api/') ||
    url.pathname.startsWith('/auth/') ||
    url.pathname.startsWith('/oauth2/') ||
    url.pathname.startsWith('/login/oauth2/')
  ) {
    return;
  }

  if (url.origin !== self.location.origin) {
    if (CDN_HOSTS.has(url.hostname)) {
      event.respondWith(staleWhileRevalidate(event.request, CDN_CACHE));
    }
    return;
  }

  if (url.pathname.startsWith('/workouts/')) {
    event.respondWith(cacheFirst(event.request, WORKOUT_IMG_CACHE));
    return;
  }

  if (
    url.pathname.startsWith('/assets/') ||
    url.pathname === '/manifest.json'
  ) {
    event.respondWith(staleWhileRevalidate(event.request, STATIC_CACHE));
    return;
  }

  // App shell navigation: Network-first, falling back to cached app shell if offline
  if (event.request.mode === 'navigate') {
    event.respondWith(
      fetch(event.request)
        .then((res) => {
          if (res && res.ok) {
            const clone = res.clone();
            caches.open(STATIC_CACHE).then((c) => {
              c.put('/index.html', clone.clone());
              if (url.pathname === '/') c.put('/', clone);
            });
          }
          return res;
        })
        .catch(() =>
          caches.match('/index.html').then((cached) => cached || caches.match('/'))
        )
    );
  }
});

// Background Sync hook: notify open clients to flush IndexedDB offline queue
self.addEventListener('sync', (event) => {
  if (event.tag === 'aniketfitness-sync') {
    event.waitUntil(
      self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((clients) => {
        for (const client of clients) {
          client.postMessage({ type: 'AF_FLUSH_QUEUE' });
        }
      })
    );
  }
});

self.addEventListener('push', (event) => {
  let payload = {
    title: 'Aniket Fitness',
    body: 'You have a new update from your coach.',
    url: '/client/dashboard'
  };
  try {
    if (event.data) {
      const parsed = event.data.json();
      payload = {
        title: parsed.title || payload.title,
        body: parsed.body || payload.body,
        url: parsed.url || payload.url
      };
    }
  } catch (e) {
    try {
      payload.body = event.data ? event.data.text() : payload.body;
    } catch (_) {}
  }

  event.waitUntil(
    self.registration.showNotification(payload.title, {
      body: payload.body,
      icon: '/assets/icons/icon-192.png',
      badge: '/assets/icons/icon-192.png',
      data: { url: payload.url }
    })
  );
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const targetUrl = (event.notification.data && event.notification.data.url) || '/client/dashboard';
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((clientList) => {
      for (const client of clientList) {
        if ('focus' in client) {
          client.navigate(targetUrl);
          return client.focus();
        }
      }
      if (self.clients.openWindow) {
        return self.clients.openWindow(targetUrl);
      }
    })
  );
});
