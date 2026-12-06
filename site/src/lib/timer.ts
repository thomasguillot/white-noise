import type { TimerMinutes } from './settings';

export const FADE_MS = 60_000;

export function endAt(now: number, minutes: TimerMinutes): number | null {
  return minutes === null ? null : now + minutes * 60_000;
}

export function fadeStartAt(end: number): number {
  return end - FADE_MS;
}

export function volumeAt(now: number, end: number | null): number {
  if (end === null) return 1;
  const start = fadeStartAt(end);
  if (now <= start) return 1;
  if (now >= end) return 0;
  return (end - now) / FADE_MS;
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
