import { describe, expect, it } from 'vitest';
import { FADE_MS, endAt, fadeStartAt, formatCountdown, volumeAt } from '../src/lib/timer';

describe('timer policy', () => {
  it('computes the end from minutes, or null for Off', () => {
    expect(endAt(1_000, 30)).toBe(1_801_000);
    expect(endAt(1_000, null)).toBeNull();
  });
  it('starts fading 60 s before the end', () => {
    expect(FADE_MS).toBe(60_000);
    expect(fadeStartAt(901_000)).toBe(841_000);
  });
  it('fades linearly over the final minute', () => {
    expect(volumeAt(0, 901_000)).toBe(1);
    expect(volumeAt(841_000, 901_000)).toBe(1);
    expect(volumeAt(871_000, 901_000)).toBe(0.5);
    expect(volumeAt(901_000, 901_000)).toBe(0);
    expect(volumeAt(950_000, 901_000)).toBe(0);
  });
  it('is full volume with no timer', () => {
    expect(volumeAt(123, null)).toBe(1);
  });
  it('pause then play is a fresh full-length timer', () => {
    expect(endAt(5_000_000, 30)).toBe(6_800_000);
  });
  it('restores full volume when changed during the fade', () => {
    const now = 871_000;
    expect(volumeAt(now, null)).toBe(1);
    expect(volumeAt(now, endAt(now, 30))).toBe(1);
  });
});

describe('long timers', () => {
  it('computes the end for 12 h and formats it', () => {
    expect(endAt(1_000, 720)).toBe(43_201_000);
    expect(formatCountdown(43_200_000)).toBe('12:00:00');
  });
});

describe('formatCountdown', () => {
  it('formats m:ss under an hour', () => {
    expect(formatCountdown(1_781_000)).toBe('29:41');
    expect(formatCountdown(59_000)).toBe('0:59');
  });
  it('formats h:mm:ss from an hour', () => {
    expect(formatCountdown(7_199_000)).toBe('1:59:59');
  });
  it('rounds up to the next whole second', () => {
    expect(formatCountdown(500)).toBe('0:01');
  });
  it('clamps negatives to zero', () => {
    expect(formatCountdown(-5)).toBe('0:00');
  });
});
