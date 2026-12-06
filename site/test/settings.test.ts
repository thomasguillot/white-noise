import { describe, expect, it } from 'vitest';
import { SOUNDS, TIMERS, loadSettings, saveSettings, stepTimer } from '../src/lib/settings';

const memory = (seed: Record<string, string> = {}) => {
  const data = { ...seed };
  return {
    data,
    getItem: (k: string) => (k in data ? data[k] : null),
    setItem: (k: string, v: string) => {
      data[k] = v;
    },
  } as unknown as Storage & { data: Record<string, string> };
};

const blocked = {
  getItem: () => {
    throw new Error('blocked');
  },
  setItem: () => {
    throw new Error('blocked');
  },
} as unknown as Storage;

describe('options', () => {
  it('lists sounds and timers in order with labels', () => {
    expect(SOUNDS.map((s) => s.key)).toEqual(['white', 'pink', 'brown']);
    expect(SOUNDS.map((s) => s.label)).toEqual(['White', 'Pink', 'Brown']);
    expect(TIMERS.map((t) => t.minutes)).toEqual([null, 30, 60, 120, 240, 480, 720]);
    expect(TIMERS.map((t) => t.label)).toEqual(['Off', '30 min', '1 h', '2 h', '4 h', '8 h', '12 h']);
  });
});

describe('stepTimer', () => {
  it('steps through the options and clamps at the ends', () => {
    expect(stepTimer(null, 1)).toBe(30);
    expect(stepTimer(720, 1)).toBe(720);
    expect(stepTimer(null, -1)).toBeNull();
    expect(stepTimer(60, -1)).toBe(30);
    expect(stepTimer(30, -1)).toBeNull();
    expect(stepTimer(480, 1)).toBe(720);
  });
});

describe('loadSettings', () => {
  it('defaults to white and Off', () => {
    expect(loadSettings(null)).toEqual({ sound: 'white', timer: null });
    expect(loadSettings(memory())).toEqual({ sound: 'white', timer: null });
  });
  it('reads a retired fan or unknown sound as white', () => {
    expect(loadSettings(memory({ 'wn:sound': 'fan' })).sound).toBe('white');
    expect(loadSettings(memory({ 'wn:sound': 'rain' })).sound).toBe('white');
  });
  it('round trips', () => {
    const s = memory();
    saveSettings(s, { sound: 'brown', timer: 60 });
    expect(s.data).toEqual({ 'wn:sound': 'brown', 'wn:timer': '60' });
    expect(loadSettings(s)).toEqual({ sound: 'brown', timer: 60 });
  });
  it('saves a partial and Off', () => {
    const s = memory({ 'wn:sound': 'pink', 'wn:timer': '30' });
    saveSettings(s, { timer: null });
    expect(loadSettings(s)).toEqual({ sound: 'pink', timer: null });
  });
  it('maps a retired option to Off', () => {
    expect(loadSettings(memory({ 'wn:timer': '15' })).timer).toBeNull();
  });
  it('tolerates garbage', () => {
    expect(loadSettings(memory({ 'wn:timer': '45', 'wn:sound': 'rain' }))).toEqual({
      sound: 'white',
      timer: null,
    });
    expect(loadSettings(memory({ 'wn:timer': 'abc' })).timer).toBeNull();
  });
  it('never throws on blocked storage', () => {
    expect(loadSettings(blocked)).toEqual({ sound: 'white', timer: null });
    expect(() => saveSettings(blocked, { sound: 'pink' })).not.toThrow();
  });
});
