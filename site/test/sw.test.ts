import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import source from '../public/sw.js?raw';

const ORIGIN = 'https://whitenoise.test';

type Listener = (event: FakeEvent) => void;

class FakeCache {
  entries = new Map<string, Response>();
  private key(input: string | { url: string }) {
    const url = new URL(typeof input === 'string' ? input : input.url, ORIGIN);
    return url.href;
  }
  async match(input: string | { url: string }, options?: { ignoreSearch?: boolean }) {
    const key = this.key(input);
    if (options?.ignoreSearch) {
      const path = new URL(key).pathname;
      for (const [k, v] of this.entries) if (new URL(k).pathname === path) return v.clone();
      return undefined;
    }
    return this.entries.get(key)?.clone();
  }
  async put(input: string | { url: string }, response: Response) {
    this.entries.set(this.key(input), response);
  }
}

class FakeEvent {
  response?: Promise<Response>;
  waits: Promise<unknown>[] = [];
  request: { method: string; url: string; mode: string; headers: Headers };
  constructor(path: string, mode = 'no-cors') {
    this.request = { method: 'GET', url: ORIGIN + path, mode, headers: new Headers() };
  }
  respondWith(p: Promise<Response>) { this.response = p; }
  waitUntil(p: Promise<unknown>) { this.waits.push(p); }
}

function load(fetchImpl: (request: { url: string }) => Promise<Response>) {
  const listeners = new Map<string, Listener>();
  const cache = new FakeCache();
  const self = {
    location: { origin: ORIGIN },
    addEventListener: (type: string, fn: Listener) => listeners.set(type, fn),
  };
  const caches = { open: async () => cache };
  const fetch = vi.fn(fetchImpl);
  new Function('self', 'caches', 'fetch', 'setTimeout', source)(
    self,
    caches,
    fetch,
    (fn: () => void, ms: number) => setTimeout(fn, ms),
  );
  const dispatch = (event: FakeEvent) => {
    listeners.get('fetch')!(event);
    return event;
  };
  return { cache, fetch, dispatch };
}

const text = async (response: Response | undefined) => response?.text();

describe('service worker', () => {
  beforeEach(() => { vi.useFakeTimers(); });
  afterEach(() => { vi.useRealTimers(); });

  it('stores a navigation under its path, not its query string', async () => {
    const { cache, dispatch } = load(async () => new Response('fresh'));
    const event = dispatch(new FakeEvent('/?fbclid=abc', 'navigate'));
    expect(await text(await event.response)).toBe('fresh');
    await Promise.all(event.waits);
    expect([...cache.entries.keys()]).toEqual([`${ORIGIN}/`]);
  });

  it('serves the cached page when the network takes longer than 3 s', async () => {
    const { cache, dispatch } = load(() => new Promise<Response>(() => {}));
    await cache.put('/', new Response('cached'));
    const event = dispatch(new FakeEvent('/?utm_source=x', 'navigate'));
    let settled = false;
    void event.response!.then(() => { settled = true; });
    await vi.advanceTimersByTimeAsync(2_999);
    expect(settled).toBe(false);
    await vi.advanceTimersByTimeAsync(1);
    expect(await text(await event.response)).toBe('cached');
  });

  it('keeps waiting for a slow network when nothing is cached', async () => {
    let resolve!: (r: Response) => void;
    const { dispatch } = load(() => new Promise<Response>((r) => { resolve = r; }));
    const event = dispatch(new FakeEvent('/', 'navigate'));
    await vi.advanceTimersByTimeAsync(5_000);
    resolve(new Response('late'));
    expect(await text(await event.response)).toBe('late');
  });

  it('falls back to the cache when the network fails', async () => {
    const { cache, dispatch } = load(() => Promise.reject(new TypeError('offline')));
    await cache.put('/', new Response('cached'));
    const event = dispatch(new FakeEvent('/', 'navigate'));
    expect(await text(await event.response)).toBe('cached');
  });

  it('serves icons and the manifest from the cache and refreshes them', async () => {
    const { cache, fetch, dispatch } = load(async (request) => new Response(`new ${new URL(request.url).pathname}`));
    await cache.put('/icons/icon-192.png', new Response('old icon'));
    await cache.put('/manifest.webmanifest', new Response('old manifest'));

    const icon = dispatch(new FakeEvent('/icons/icon-192.png'));
    const manifest = dispatch(new FakeEvent('/manifest.webmanifest'));
    expect(await text(await icon.response)).toBe('old icon');
    expect(await text(await manifest.response)).toBe('old manifest');
    await Promise.all([...icon.waits, ...manifest.waits]);

    expect(fetch).toHaveBeenCalledTimes(2);
    expect(await text(await cache.match('/icons/icon-192.png'))).toBe('new /icons/icon-192.png');
    expect(await text(await cache.match('/manifest.webmanifest'))).toBe('new /manifest.webmanifest');
  });

  it('keeps the audio cache-first', async () => {
    const { cache, fetch, dispatch } = load(async () => new Response('network'));
    await cache.put('/audio/brown.m4a', new Response('cached audio'));
    const event = dispatch(new FakeEvent('/audio/brown.m4a'));
    expect(await text(await event.response)).toBe('cached audio');
    expect(fetch).not.toHaveBeenCalled();
  });
});
