export interface LockSentinel {
  release(): Promise<void>;
  addEventListener(type: 'release', listener: () => void): void;
}

export interface LockApi {
  request(type: 'screen'): Promise<LockSentinel>;
}

export type LockResult = 'held' | 'unsupported' | 'failed' | 'stale';

export interface ScreenLock {
  readonly held: boolean;
  acquire(): Promise<LockResult>;
  release(): void;
}

export function createScreenLock(api: LockApi | undefined, wanted: () => boolean): ScreenLock {
  let generation = 0;
  let sentinel: LockSentinel | null = null;

  return {
    get held() {
      return sentinel !== null;
    },
    async acquire() {
      if (!api) return 'unsupported';
      const mine = ++generation;
      try {
        const next = await api.request('screen');
        if (mine !== generation || !wanted()) {
          void next.release();
          return 'stale';
        }
        if (sentinel) void sentinel.release();
        sentinel = next;
        next.addEventListener('release', () => {
          if (sentinel === next) sentinel = null;
        });
        return 'held';
      } catch {
        return mine === generation ? 'failed' : 'stale';
      }
    },
    release() {
      generation++;
      const current = sentinel;
      sentinel = null;
      void current?.release();
    },
  };
}
