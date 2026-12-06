import { describe, expect, it } from 'vitest';
import { SOUNDS, TIMERS, loadSettings, saveSettings } from '../src/lib/settings';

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
    expect(SOUNDS.map((s) => s.key)).toEqual(['brown', 'pink', 'white', 'fan']);
    expect(SOUNDS.map((s) => s.label)).toEqual(['Brown', 'Pink', 'White', 'Fan']);
    expect(TIMERS.map((t) => t.minutes)).toEqual([null, 15, 30, 60, 120]);
    expect(TIMERS.map((t) => t.label)).toEqual(['Off', '15 min', '30 min', '1 h', '2 h']);
  });
});

describe('loadSettings', () => {
  it('defaults to brown and Off', () => {
    expect(loadSettings(null)).toEqual({ sound: 'brown', timer: null });
    expect(loadSettings(memory())).toEqual({ sound: 'brown', timer: null });
  });
  it('round trips', () => {
    const s = memory();
    saveSettings(s, { sound: 'fan', timer: 60 });
    expect(s.data).toEqual({ 'wn:sound': 'fan', 'wn:timer': '60' });
    expect(loadSettings(s)).toEqual({ sound: 'fan', timer: 60 });
  });
  it('saves a partial and Off', () => {
    const s = memory({ 'wn:sound': 'pink', 'wn:timer': '30' });
    saveSettings(s, { timer: null });
    expect(loadSettings(s)).toEqual({ sound: 'pink', timer: null });
  });
  it('tolerates garbage', () => {
    expect(loadSettings(memory({ 'wn:timer': '45', 'wn:sound': 'rain' }))).toEqual({
      sound: 'brown',
      timer: null,
    });
    expect(loadSettings(memory({ 'wn:timer': 'abc' })).timer).toBeNull();
  });
  it('never throws on blocked storage', () => {
    expect(loadSettings(blocked)).toEqual({ sound: 'brown', timer: null });
    expect(() => saveSettings(blocked, { sound: 'pink' })).not.toThrow();
  });
});
