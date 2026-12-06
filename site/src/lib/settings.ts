export type Sound = 'brown' | 'pink' | 'white' | 'fan';
export type TimerMinutes = null | 30 | 60 | 120 | 240 | 480 | 720;

export const SOUND_KEY = 'wn:sound';
export const TIMER_KEY = 'wn:timer';

export const SOUNDS: readonly { key: Sound; label: string }[] = [
  { key: 'brown', label: 'Brown' },
  { key: 'pink', label: 'Pink' },
  { key: 'white', label: 'White' },
  { key: 'fan', label: 'Fan' },
];

export const TIMERS: readonly { minutes: TimerMinutes; label: string }[] = [
  { minutes: null, label: 'Off' },
  { minutes: 30, label: '30 min' },
  { minutes: 60, label: '1 h' },
  { minutes: 120, label: '2 h' },
  { minutes: 240, label: '4 h' },
  { minutes: 480, label: '8 h' },
  { minutes: 720, label: '12 h' },
];

export function stepTimer(current: TimerMinutes, direction: -1 | 1): TimerMinutes {
  const index = TIMERS.findIndex((t) => t.minutes === current);
  const next = Math.min(TIMERS.length - 1, Math.max(0, index + direction));
  return TIMERS[next].minutes;
}

export interface Settings {
  sound: Sound;
  timer: TimerMinutes;
}

function read(storage: Storage | null, key: string): string | null {
  try {
    return storage?.getItem(key) ?? null;
  } catch {
    return null;
  }
}

export function loadSettings(storage: Storage | null): Settings {
  const sound = read(storage, SOUND_KEY);
  const timer = read(storage, TIMER_KEY);
  return {
    sound: SOUNDS.find((s) => s.key === sound)?.key ?? 'brown',
    timer: TIMERS.find((t) => t.minutes !== null && String(t.minutes) === timer)?.minutes ?? null,
  };
}

export function saveSettings(storage: Storage | null, partial: Partial<Settings>): void {
  try {
    if (partial.sound !== undefined) storage?.setItem(SOUND_KEY, partial.sound);
    if (partial.timer !== undefined) {
      storage?.setItem(TIMER_KEY, partial.timer === null ? 'off' : String(partial.timer));
    }
  } catch {}
}
