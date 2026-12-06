import { describe, expect, it, vi } from 'vitest';
import { createScreenLock, type LockApi, type LockSentinel } from '../src/lib/wakelock';

class FakeSentinel implements LockSentinel {
  released = false;
  private listeners: (() => void)[] = [];
  release = vi.fn(() => {
    this.released = true;
    this.listeners.forEach((fn) => fn());
    return Promise.resolve();
  });
  addEventListener(_: 'release', listener: () => void) { this.listeners.push(listener); }
}

function deferredApi() {
  const pending: { resolve: (s: FakeSentinel) => void; reject: (e: unknown) => void }[] = [];
  const api: LockApi = {
    request: () => new Promise<LockSentinel>((resolve, reject) => { pending.push({ resolve, reject }); }),
  };
  return { api, pending };
}

describe('createScreenLock', () => {
  it('reports when the API is missing', async () => {
    const lock = createScreenLock(undefined, () => true);
    expect(await lock.acquire()).toBe('unsupported');
    expect(lock.held).toBe(false);
  });

  it('holds the sentinel and releases it', async () => {
    const { api, pending } = deferredApi();
    const lock = createScreenLock(api, () => true);
    const result = lock.acquire();
    const sentinel = new FakeSentinel();
    pending[0].resolve(sentinel);
    expect(await result).toBe('held');
    expect(lock.held).toBe(true);
    lock.release();
    expect(sentinel.released).toBe(true);
    expect(lock.held).toBe(false);
  });

  it('releases a request that resolves after play, pause, play', async () => {
    const { api, pending } = deferredApi();
    const lock = createScreenLock(api, () => true);
    const first = lock.acquire();
    lock.release();
    const second = lock.acquire();
    const a = new FakeSentinel();
    const b = new FakeSentinel();
    pending[0].resolve(a);
    pending[1].resolve(b);
    expect(await first).toBe('stale');
    expect(await second).toBe('held');
    expect(a.released).toBe(true);
    expect(b.released).toBe(false);
    lock.release();
    expect(b.released).toBe(true);
    expect(lock.held).toBe(false);
  });

  it('keeps only the latest of two overlapping requests, whichever resolves first', async () => {
    const { api, pending } = deferredApi();
    const lock = createScreenLock(api, () => true);
    const first = lock.acquire();
    const second = lock.acquire();
    const a = new FakeSentinel();
    const b = new FakeSentinel();
    pending[1].resolve(b);
    expect(await second).toBe('held');
    pending[0].resolve(a);
    expect(await first).toBe('stale');
    expect(a.released).toBe(true);
    lock.release();
    expect(b.released).toBe(true);
  });

  it('releases a sentinel that arrives after playback stopped', async () => {
    const { api, pending } = deferredApi();
    let playing = true;
    const lock = createScreenLock(api, () => playing);
    const result = lock.acquire();
    playing = false;
    const sentinel = new FakeSentinel();
    pending[0].resolve(sentinel);
    expect(await result).toBe('stale');
    expect(sentinel.released).toBe(true);
    expect(lock.held).toBe(false);
  });

  it('reports a failed request, unless a newer one replaced it', async () => {
    const { api, pending } = deferredApi();
    const lock = createScreenLock(api, () => true);
    const first = lock.acquire();
    pending[0].reject(new Error('denied'));
    expect(await first).toBe('failed');
    const stale = lock.acquire();
    lock.release();
    pending[1].reject(new Error('denied'));
    expect(await stale).toBe('stale');
  });

  it('forgets the sentinel when the browser releases it', async () => {
    const { api, pending } = deferredApi();
    const lock = createScreenLock(api, () => true);
    const result = lock.acquire();
    const sentinel = new FakeSentinel();
    pending[0].resolve(sentinel);
    await result;
    void sentinel.release();
    expect(lock.held).toBe(false);
  });
});
