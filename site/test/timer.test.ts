import { describe, expect, it } from 'vitest';
import { endAt, fadeCurve, fadeMs, fadeStartAt, formatCountdown, volumeAt } from '../src/lib/timer';

describe('timer policy', () => {
  it('computes the end from minutes, or null for Off', () => {
    expect(endAt(1_000, 30)).toBe(1_801_000);
    expect(endAt(1_000, null)).toBeNull();
  });
  it('scales the fade with the timer, up to 30 s', () => {
    expect(fadeMs(30)).toBe(15_000);
    expect(fadeMs(60)).toBe(30_000);
    expect(fadeMs(720)).toBe(30_000);
    expect(fadeMs(null)).toBe(0);
  });
  it('starts fading one fade length before the end', () => {
    expect(fadeStartAt(901_000, 30)).toBe(886_000);
    expect(fadeStartAt(901_000, 720)).toBe(871_000);
  });
  it('fades along (1 − p)³', () => {
    expect(volumeAt(0, 901_000, 30)).toBe(1);
    expect(volumeAt(886_000, 901_000, 30)).toBe(1);
    expect(volumeAt(893_500, 901_000, 30)).toBe(0.125);
    expect(volumeAt(891_000, 901_000, 30)).toBeCloseTo(8 / 27, 10);
    expect(volumeAt(901_000, 901_000, 30)).toBe(0);
    expect(volumeAt(950_000, 901_000, 30)).toBe(0);
    expect(volumeAt(886_000, 901_000, 60)).toBe(0.125);
  });
  it('is full volume with no timer', () => {
    expect(volumeAt(123, null, null)).toBe(1);
  });
  it('pause then play is a fresh full-length timer', () => {
    expect(endAt(5_000_000, 30)).toBe(6_800_000);
  });
  it('restores full volume when changed during the fade', () => {
    const now = 893_500;
    expect(volumeAt(now, 901_000, 30)).toBe(0.125);
    expect(volumeAt(now, endAt(now, null), null)).toBe(1);
    expect(volumeAt(now, endAt(now, 30), 30)).toBe(1);
    expect(volumeAt(now, endAt(now, 60), 60)).toBe(1);
  });
});

describe('fadeCurve', () => {
  it('samples the fade from 1 down to exactly 0', () => {
    const curve = fadeCurve(64);
    expect(curve).toHaveLength(65);
    expect(curve[0]).toBe(1);
    expect(curve[32]).toBe(0.125);
    expect(curve[64]).toBe(0);
    for (let i = 1; i < curve.length; i++) expect(curve[i]).toBeLessThan(curve[i - 1]);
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
