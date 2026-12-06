import { endAt, fadeCurve, fadeMs, fadeStartAt } from './timer';
import type { Sound, TimerMinutes } from './settings';

export const LOAD_ERROR = 'Couldn’t load the sound. Check your connection and try again.';

const LOOP_SECONDS = 30;
const ENCODER_DELAY_S = 3072 / 48_000;
const FADE_IN_S = 2;
const FADE_OUT_S = 0.4;
const DIP_S = 0.4;
const TIMER_FADE_STEPS = 64;
const RESUME_WAIT_MS = 1000;

export interface EngineState {
  playing: boolean;
  end: number | null;
  error: string | null;
}

export interface Engine {
  play(sound: Sound, minutes: TimerMinutes): Promise<void>;
  pause(): void;
  setSound(sound: Sound): void;
  setTimer(minutes: TimerMinutes): void;
  recover(): Promise<void>;
  readonly state: EngineState;
  subscribe(fn: () => void): () => void;
}

export interface EngineDeps {
  createContext: () => AudioContext;
  fetchLoop: (sound: Sound) => Promise<ArrayBuffer>;
  now: () => number;
}

export function loopRegion(bufferLength: number, sampleRate: number): { start: number; end: number } {
  const duration = bufferLength / sampleRate;
  if (duration <= LOOP_SECONDS) return { start: 0, end: duration >= LOOP_SECONDS - 1e-6 ? LOOP_SECONDS : duration };
  const start = Math.min(ENCODER_DELAY_S, duration - LOOP_SECONDS);
  return { start, end: start + LOOP_SECONDS };
}

const isRunning = (c: AudioContext) => c.state === 'running';

interface Voice {
  source: AudioBufferSourceNode;
  gain: GainNode;
}

export function createEngine(deps: EngineDeps): Engine {
  let ctx: AudioContext | null = null;
  let master: GainNode | null = null;
  let voice: Voice | null = null;
  let sound: Sound = 'white';
  let state: EngineState = { playing: false, end: null, error: null };
  let token = 0;
  let fadeInEnd = 0;
  let staleVoice: Voice | null = null;
  let endTimer: ReturnType<typeof setTimeout> | undefined;
  let suspendTimer: ReturnType<typeof setTimeout> | undefined;
  const buffers = new Map<Sound, AudioBuffer>();
  const listeners = new Set<() => void>();

  const set = (patch: Partial<EngineState>) => {
    state = { ...state, ...patch };
    listeners.forEach((fn) => fn());
  };

  const clearTimers = () => {
    clearTimeout(endTimer);
    endTimer = undefined;
  };

  async function load(s: Sound): Promise<AudioBuffer> {
    const cached = buffers.get(s);
    if (cached) return cached;
    const data = await deps.fetchLoop(s);
    const buffer = await ctx!.decodeAudioData(data);
    buffers.set(s, buffer);
    return buffer;
  }

  function startVoice(buffer: AudioBuffer, gainFrom: number): Voice {
    const c = ctx!;
    const source = c.createBufferSource();
    const gain = c.createGain();
    const region = loopRegion(buffer.length, buffer.sampleRate);
    source.buffer = buffer;
    source.loop = true;
    source.loopStart = region.start;
    source.loopEnd = region.end;
    gain.gain.value = gainFrom;
    source.connect(gain);
    gain.connect(master!);
    source.start(0, region.start);
    return { source, gain };
  }

  function stopVoice(v: Voice | null) {
    if (!v) return;
    try { v.source.stop(); } catch { /* already stopped */ }
    v.source.disconnect();
    v.gain.disconnect();
  }

  function scheduleTimer(minutes: TimerMinutes) {
    clearTimers();
    const end = endAt(deps.now(), minutes);
    set({ end });
    if (end === null) return;
    const now = deps.now();
    if (ctx && master) {
      const start = ctx.currentTime + (fadeStartAt(end, minutes) - now) / 1000;
      const duration = fadeMs(minutes) / 1000;
      const param = master.gain;
      param.setValueAtTime(1, start);
      // Segments, not setValueCurveAtTime: Firefox rejects events inside a curve, so Off mid-fade would throw.
      fadeCurve(TIMER_FADE_STEPS).forEach((gain, i) => {
        if (i > 0) param.linearRampToValueAtTime(gain, start + (duration * i) / TIMER_FADE_STEPS);
      });
    }
    endTimer = setTimeout(() => finish(), Math.max(0, end - now));
  }

  function finish() {
    clearTimers();
    token++;
    stopVoice(voice);
    voice = null;
    set({ playing: false, end: null });
    void ctx?.suspend();
  }

  async function play(s: Sound, minutes: TimerMinutes): Promise<void> {
    if (state.playing) {
      engine.setSound(s);
      engine.setTimer(minutes);
      return;
    }
    clearTimeout(suspendTimer);
    stopVoice(staleVoice);
    staleVoice = null;
    if (!ctx) {
      ctx = deps.createContext();
      master = ctx.createGain();
      master.gain.value = 0;
      master.connect(ctx.destination);
    }
    const resumed = ctx.resume();
    const mine = ++token;
    sound = s;
    set({ error: null });
    try {
      let buffer = await load(s);
      while (sound !== s) {
        s = sound;
        buffer = await load(s);
      }
      await resumed;
      if (mine !== token) return;
      stopVoice(voice);
      voice = startVoice(buffer, 1);
      const t = ctx.currentTime;
      master!.gain.cancelScheduledValues(t);
      master!.gain.setValueAtTime(0, t);
      master!.gain.linearRampToValueAtTime(1, t + FADE_IN_S);
      fadeInEnd = t + FADE_IN_S;
      set({ playing: true });
      scheduleTimer(minutes);
    } catch {
      if (mine !== token) return;
      void ctx.suspend();
      set({ playing: false, end: null, error: LOAD_ERROR });
    }
  }

  function pause() {
    clearTimers();
    token++;
    if (!ctx || !master) {
      set({ playing: false, end: null });
      return;
    }
    const t = ctx.currentTime;
    master.gain.cancelScheduledValues(t);
    master.gain.setValueAtTime(master.gain.value, t);
    master.gain.linearRampToValueAtTime(0, t + FADE_OUT_S);
    set({ playing: false, end: null });
    if (voice) {
      stopVoice(staleVoice);
      staleVoice = voice;
      voice = null;
    }
    clearTimeout(suspendTimer);
    suspendTimer = setTimeout(() => {
      stopVoice(staleVoice);
      staleVoice = null;
      void ctx?.suspend();
    }, FADE_OUT_S * 1000);
  }

  function setSound(s: Sound) {
    if (s === sound && (!state.playing || voice)) return;
    sound = s;
    if (!state.playing || !ctx) return;
    const mine = ++token;
    const old = voice;
    voice = null;
    if (old) {
      const t = ctx.currentTime;
      old.gain.gain.cancelScheduledValues(t);
      old.gain.gain.setValueAtTime(old.gain.gain.value, t);
      old.gain.gain.linearRampToValueAtTime(0, t + DIP_S);
      setTimeout(() => stopVoice(old), DIP_S * 1000);
    }
    const dipDone = new Promise<void>((r) => setTimeout(r, DIP_S * 1000));
    void (async () => {
      try {
        const buffer = await load(s);
        await dipDone;
        if (mine !== token || !ctx) return;
        const v = startVoice(buffer, 0);
        const t = ctx.currentTime;
        v.gain.gain.setValueAtTime(0, t);
        v.gain.gain.linearRampToValueAtTime(1, t + DIP_S);
        voice = v;
      } catch {
        if (mine !== token) return;
        clearTimers();
        void ctx?.suspend();
        set({ playing: false, end: null, error: LOAD_ERROR });
      }
    })();
  }

  function setTimer(minutes: TimerMinutes) {
    if (!state.playing || !ctx || !master) return;
    const t = ctx.currentTime;
    master.gain.cancelScheduledValues(t);
    master.gain.setValueAtTime(master.gain.value, t);
    master.gain.linearRampToValueAtTime(1, Math.max(fadeInEnd, t + 0.1));
    scheduleTimer(minutes);
  }

  async function recover(): Promise<void> {
    const c = ctx;
    if (!state.playing || !c || isRunning(c)) return;
    await Promise.race([
      c.resume().catch(() => {}),
      new Promise<void>((r) => setTimeout(r, RESUME_WAIT_MS)),
    ]);
    if (state.playing && ctx === c && !isRunning(c)) finish();
  }

  const engine: Engine = {
    play,
    pause,
    setSound,
    setTimer,
    recover,
    get state() { return state; },
    subscribe(fn) {
      listeners.add(fn);
      return () => { listeners.delete(fn); };
    },
  };
  return engine;
}
