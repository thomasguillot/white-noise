const VERSION = 'dev';
const BUILD_ASSETS = [];
const CACHE = `wn-${VERSION}`;
const SHELL = [
  '/',
  '/manifest.webmanifest',
  '/icons/favicon.svg',
  '/icons/icon-192.png',
  '/icons/icon-512.png',
  '/icons/icon-maskable-512.png',
  '/icons/apple-touch-icon.png',
  '/audio/white.m4a',
  '/audio/pink.m4a',
  '/audio/brown.m4a',
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE)
      .then((cache) => cache.addAll([...SHELL, ...BUILD_ASSETS].map((url) => new Request(url, { cache: 'reload' }))))
      .then(() => self.skipWaiting()),
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k.startsWith('wn-') && k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  );
});

const NAVIGATION_TIMEOUT_MS = 3000;

const pathOf = (request) => new URL(request.url).pathname;

const isRevalidated = (pathname) => pathname === '/manifest.webmanifest' || pathname.startsWith('/icons/');

async function networkFirst(event) {
  const cache = await caches.open(CACHE);
  const key = pathOf(event.request);
  const fromCache = async () => (await cache.match(key)) ?? (await cache.match('/'));
  const network = fetch(event.request).then(async (response) => {
    if (response.ok) await cache.put(key, response.clone());
    return response;
  });
  event.waitUntil(network.catch(() => {}));
  const timeout = new Promise((resolve) => setTimeout(resolve, NAVIGATION_TIMEOUT_MS)).then(fromCache);
  try {
    return (await Promise.race([network, timeout])) ?? (await network);
  } catch (error) {
    const cached = await fromCache();
    if (cached) return cached;
    throw error;
  }
}

async function staleWhileRevalidate(event) {
  const cache = await caches.open(CACHE);
  const key = pathOf(event.request);
  const network = fetch(event.request).then(async (response) => {
    if (response.ok) await cache.put(key, response.clone());
    return response;
  });
  event.waitUntil(network.catch(() => {}));
  return (await cache.match(key)) ?? network;
}

async function cacheFirst(request) {
  const cache = await caches.open(CACHE);
  const cached = await cache.match(request, { ignoreSearch: true });
  if (cached) return cached;
  const response = await fetch(request);
  if (response.ok) await cache.put(request, response.clone());
  return response;
}

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET') return;
  const url = new URL(request.url);
  if (url.origin !== self.location.origin) return;
  if (request.mode === 'navigate' || request.headers.get('accept')?.includes('text/html')) {
    event.respondWith(networkFirst(event));
  } else if (isRevalidated(url.pathname)) {
    event.respondWith(staleWhileRevalidate(event));
  } else if (url.pathname.startsWith('/audio/') || url.pathname.startsWith('/_astro/') || SHELL.includes(url.pathname)) {
    event.respondWith(cacheFirst(request));
  }
});
