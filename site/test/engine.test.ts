import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { createEngine, loopRegion, LOAD_ERROR } from '../src/lib/engine';
import type { Sound } from '../src/lib/settings';

class FakeParam {
  value = 1;
  calls: [string, ...number[]][] = [];
  cancelScheduledValues(t: number) { this.calls.push(['cancel', t]); }
  setValueAtTime(v: number, t: number) { this.value = v; this.calls.push(['set', v, t]); }
  linearRampToValueAtTime(v: number, t: number) { this.calls.push(['ramp', v, t]); }
  setTargetAtTime(v: number, t: number, c: number) { this.calls.push(['target', v, t, c]); }
}
class FakeGain { gain = new FakeParam(); connect = vi.fn(); disconnect = vi.fn(); }
class FakeSource {
  buffer: unknown = null; loop = false; loopStart = 0; loopEnd = 0;
  connect = vi.fn(); disconnect = vi.fn();
  start = vi.fn(); stop = vi.fn();
}
class FakeContext {
  currentTime = 0;
  state = 'running';
  destination = {};
  sources: FakeSource[] = [];
  gains: FakeGain[] = [];
  resume = vi.fn(() => Promise.resolve());
  suspend = vi.fn(() => Promise.resolve());
  createGain() { const g = new FakeGain(); this.gains.push(g); return g; }
  createBufferSource() { const s = new FakeSource(); this.sources.push(s); return s; }
  decodeAudioData = vi.fn((_: ArrayBuffer) =>
    Promise.resolve({ length: 1_440_000, sampleRate: 48_000, duration: 30, id: ++this.decoded }));
  decoded = 0;
}

function setup(fetchLoop?: (s: Sound) => Promise<ArrayBuffer>) {
  const ctx = new FakeContext();
  let t = 1_000_000;
  const fetch = vi.fn(fetchLoop ?? (() => Promise.resolve(new ArrayBuffer(8))));
  const engine = createEngine({
    createContext: () => ctx as unknown as AudioContext,
    fetchLoop: fetch,
    now: () => t,
  });
  return { ctx, engine, fetch, advance: (ms: number) => { t += ms; } };
}

describe('loopRegion', () => {
  it('uses the whole buffer when it is exactly 30 s', () => {
    expect(loopRegion(1_440_000, 48_000)).toEqual({ start: 0, end: 30 });
  });
  it('skips the encoder delay when the edit list was ignored', () => {
    const r = loopRegion(1_445_888, 48_000);
    expect(r.start).toBeCloseTo(3072 / 48_000, 10);
    expect(r.end).toBeCloseTo(3072 / 48_000 + 30, 10);
  });
  it('handles a buffer resampled to 44.1 kHz', () => {
    expect(loopRegion(1_323_000, 44_100)).toEqual({ start: 0, end: 30 });
  });
  it('never loops past the end of a slightly long buffer', () => {
    const r = loopRegion(1_441_000, 48_000);
    expect(r.end).toBeCloseTo(1_441_000 / 48_000, 10);
    expect(r.end - r.start).toBeCloseTo(30, 10);
  });
});

describe('engine', () => {
  beforeEach(() => { vi.useFakeTimers(); });
  afterEach(() => { vi.useRealTimers(); });

  it('plays a looping source and pauses', async () => {
    const { ctx, engine } = setup();
    await engine.play('brown', null);
    expect(engine.state.playing).toBe(true);
    expect(ctx.sources).toHaveLength(1);
    expect(ctx.sources[0].loop).toBe(true);
    expect(ctx.sources[0].start).toHaveBeenCalledTimes(1);
    expect(engine.state.end).toBeNull();
    engine.pause();
    expect(engine.state.playing).toBe(false);
    vi.advanceTimersByTime(400);
    expect(ctx.suspend).toHaveBeenCalled();
  });

  it('calls resume synchronously inside play', () => {
    const { ctx, engine } = setup();
    void engine.play('brown', null);
    expect(ctx.resume).toHaveBeenCalledTimes(1);
  });

  it('sets the end from the timer', async () => {
    const { engine } = setup();
    await engine.play('pink', 30);
    expect(engine.state.end).toBe(1_000_000 + 1_800_000);
  });

  it('caches decoded buffers per sound', async () => {
    const { ctx, engine, fetch } = setup();
    await engine.play('brown', null);
    engine.pause();
    await engine.play('brown', null);
    expect(fetch).toHaveBeenCalledTimes(1);
    expect(ctx.decodeAudioData).toHaveBeenCalledTimes(1);
  });

  it('reports a load failure without starting anything', async () => {
    const { ctx, engine } = setup(() => Promise.reject(new Error('offline')));
    await expect(engine.play('brown', null)).resolves.toBeUndefined();
    expect(engine.state.playing).toBe(false);
    expect(engine.state.error).toBe(LOAD_ERROR);
    expect(LOAD_ERROR).toBe('Couldn’t load the sound. Check your connection and try again.');
    expect(ctx.sources).toHaveLength(0);
  });

  it('clears the error on the next play', async () => {
    let fail = true;
    const { engine } = setup(() => (fail ? Promise.reject(new Error('x')) : Promise.resolve(new ArrayBuffer(8))));
    await engine.play('brown', null);
    fail = false;
    await engine.play('brown', null);
    expect(engine.state.error).toBeNull();
    expect(engine.state.playing).toBe(true);
  });

  it('schedules the scaled, curved fade on the audio clock', async () => {
    const { ctx, engine } = setup();
    ctx.currentTime = 10;
    await engine.play('brown', 30);
    const master = ctx.gains[0].gain;
    const fade = master.calls.slice(master.calls.findIndex((c) => c[0] === 'set' && c[2] === 1795));
    expect(fade[0]).toEqual(['set', 1, 1795]);
    expect(fade).toContainEqual(['ramp', 0.125, 1802.5]);
    expect(fade.at(-1)).toEqual(['ramp', 0, 1810]);
    const times = fade.map((c) => c[2]);
    expect(times).toEqual([...times].sort((a, b) => a - b));
  });

  it('fades a 12 h timer over 30 s', async () => {
    const { ctx, engine } = setup();
    await engine.play('brown', 720);
    const master = ctx.gains[0].gain;
    expect(master.calls).toContainEqual(['set', 1, 43_170]);
    expect(master.calls).toContainEqual(['ramp', 0.125, 43_185]);
    expect(master.calls.at(-1)).toEqual(['ramp', 0, 43_200]);
  });

  it('keeps the fade-in when the timer changes during it', async () => {
    const { ctx, engine } = setup();
    await engine.play('brown', 30);
    ctx.currentTime = 1;
    engine.setTimer(60);
    const master = ctx.gains[0].gain;
    expect(master.calls.some((c) => c[0] === 'ramp' && c[1] === 1 && c[2] === 2)).toBe(true);
    expect(master.calls.some((c) => c[0] === 'ramp' && c[1] === 1 && c[2] < 2)).toBe(false);
  });

  it('stops after the timer ends', async () => {
    const { ctx, engine, advance } = setup();
    await engine.play('brown', 30);
    vi.advanceTimersByTime(1_800_000);
    advance(1_800_000);
    advance(60_000);
    expect(engine.state.playing).toBe(false);
    expect(engine.state.end).toBeNull();
    expect(ctx.suspend).toHaveBeenCalled();
  });

  it('restarts the timer from now, and Off restores full volume mid-fade', async () => {
    const { ctx, engine, advance } = setup();
    await engine.play('brown', 30);
    vi.advanceTimersByTime(1_792_500);
    advance(1_792_500);
    ctx.currentTime = 1_792.5;
    const master = ctx.gains[0].gain;
    master.value = 0.125;
    master.calls = [];
    engine.setTimer(null);
    expect(engine.state.end).toBeNull();
    expect(master.calls).toEqual([
      ['cancel', 1_792.5],
      ['set', 0.125, 1_792.5],
      ['ramp', 1, 1_792.6],
    ]);
    vi.advanceTimersByTime(3_600_000);
    expect(engine.state.playing).toBe(true);
    engine.setTimer(60);
    expect(engine.state.end).toBe(1_000_000 + 1_792_500 + 3_600_000);
  });

  it('does not leak a source on pause then immediate play', async () => {
    const { ctx, engine } = setup();
    await engine.play('brown', null);
    engine.pause();
    await engine.play('brown', null);
    expect(ctx.sources[0].stop).toHaveBeenCalled();
    expect(ctx.sources).toHaveLength(2);
    expect(ctx.sources[1].stop).not.toHaveBeenCalled();
  });

  it('does not leak a source on a double pause then play', async () => {
    const { ctx, engine } = setup();
    await engine.play('brown', null);
    engine.pause();
    engine.pause();
    await engine.play('brown', null);
    expect(ctx.sources[0].stop).toHaveBeenCalled();
    expect(ctx.sources).toHaveLength(2);
    expect(ctx.sources[1].stop).not.toHaveBeenCalled();
    vi.advanceTimersByTime(1000);
    expect(ctx.sources[1].stop).not.toHaveBeenCalled();
  });

  it('plays the latest sound when it changes during the initial load', async () => {
    let release!: () => void;
    const gate = new Promise<void>((r) => { release = r; });
    const { ctx, engine, fetch } = setup(async () => { await gate; return new ArrayBuffer(8); });
    const p = engine.play('brown', null);
    engine.setSound('pink');
    release();
    await p;
    const buffers = ctx.decodeAudioData.mock.calls.length;
    expect(buffers).toBe(2);
    expect(fetch).toHaveBeenLastCalledWith('pink');
    expect((ctx.sources[0].buffer as { id: number }).id).toBe(2);
    expect(ctx.sources).toHaveLength(1);
    expect(engine.state.playing).toBe(true);
  });

  it('pause cancels the timer', async () => {
    const { engine } = setup();
    await engine.play('brown', 30);
    engine.pause();
    expect(engine.state.end).toBeNull();
    vi.advanceTimersByTime(1_000_000);
    expect(engine.state.playing).toBe(false);
  });

  it('swaps the source when the sound changes while playing', async () => {
    const { ctx, engine, fetch } = setup();
    await engine.play('brown', null);
    engine.setSound('pink');
    await vi.advanceTimersByTimeAsync(0);
    await vi.advanceTimersByTimeAsync(400);
    expect(fetch).toHaveBeenCalledTimes(2);
    expect(ctx.sources).toHaveLength(2);
    expect(ctx.sources[0].stop).toHaveBeenCalled();
    expect(ctx.sources[1].start).toHaveBeenCalled();
  });

  it('notifies subscribers and supports unsubscribe', async () => {
    const { engine } = setup();
    const fn = vi.fn();
    const off = engine.subscribe(fn);
    await engine.play('brown', null);
    expect(fn).toHaveBeenCalled();
    off();
    fn.mockClear();
    engine.pause();
    expect(fn).not.toHaveBeenCalled();
  });

  describe('recover', () => {
    it('leaves a running context alone', async () => {
      const { ctx, engine } = setup();
      await engine.play('brown', 30);
      ctx.resume.mockClear();
      await engine.recover();
      expect(ctx.resume).not.toHaveBeenCalled();
      expect(engine.state.playing).toBe(true);
    });

    it('keeps playing when a suspended context resumes', async () => {
      const { ctx, engine } = setup();
      await engine.play('brown', 30);
      ctx.state = 'suspended';
      ctx.resume.mockImplementation(() => { ctx.state = 'running'; return Promise.resolve(); });
      await engine.recover();
      expect(engine.state.playing).toBe(true);
      expect(engine.state.end).not.toBeNull();
      expect(ctx.sources[0].stop).not.toHaveBeenCalled();
    });

    it('unlatches without an error when the context stays interrupted', async () => {
      const { ctx, engine } = setup();
      await engine.play('brown', 30);
      ctx.state = 'interrupted';
      await engine.recover();
      expect(engine.state).toEqual({ playing: false, end: null, error: null });
      expect(ctx.sources[0].stop).toHaveBeenCalled();
      vi.advanceTimersByTime(3_600_000);
      expect(engine.state.playing).toBe(false);
    });

    it('unlatches when resume fails', async () => {
      const { ctx, engine } = setup();
      await engine.play('brown', null);
      ctx.state = 'suspended';
      ctx.resume.mockImplementation(() => Promise.reject(new Error('not allowed')));
      await engine.recover();
      expect(engine.state).toEqual({ playing: false, end: null, error: null });
    });

    it('unlatches when resume never settles', async () => {
      const { ctx, engine } = setup();
      await engine.play('brown', null);
      ctx.state = 'suspended';
      ctx.resume.mockImplementation(() => new Promise<void>(() => {}));
      const done = engine.recover();
      await vi.advanceTimersByTimeAsync(999);
      expect(engine.state.playing).toBe(true);
      await vi.advanceTimersByTimeAsync(1);
      await done;
      expect(engine.state.playing).toBe(false);
      expect(engine.state.error).toBeNull();
    });

    it('does nothing while paused', async () => {
      const { ctx, engine } = setup();
      await engine.play('brown', null);
      engine.pause();
      ctx.state = 'suspended';
      ctx.resume.mockClear();
      await engine.recover();
      expect(ctx.resume).not.toHaveBeenCalled();
    });
  });
});
