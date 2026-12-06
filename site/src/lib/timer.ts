import type { TimerMinutes } from './settings';

const MAX_FADE_MS = 30_000;

export function fadeMs(minutes: TimerMinutes): number {
  return minutes === null ? 0 : Math.min(MAX_FADE_MS, (minutes * 60_000) / 120);
}

export function endAt(now: number, minutes: TimerMinutes): number | null {
  return minutes === null ? null : now + minutes * 60_000;
}

export function fadeStartAt(end: number, minutes: TimerMinutes): number {
  return end - fadeMs(minutes);
}

function fadeGain(progress: number): number {
  return (1 - progress) ** 3;
}

export function volumeAt(now: number, end: number | null, minutes: TimerMinutes): number {
  if (end === null || minutes === null) return 1;
  const start = fadeStartAt(end, minutes);
  if (now <= start) return 1;
  if (now >= end) return 0;
  return fadeGain((now - start) / fadeMs(minutes));
}

export function fadeCurve(steps: number): number[] {
  return Array.from({ length: steps + 1 }, (_, i) => fadeGain(i / steps));
}

export function formatCountdown(ms: number): string {
  const total = Math.max(0, Math.ceil(ms / 1000));
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  const ss = String(s).padStart(2, '0');
  if (h > 0) return `${h}:${String(m).padStart(2, '0')}:${ss}`;
  return `${m}:${ss}`;
}
