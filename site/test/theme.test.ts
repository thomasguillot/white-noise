import { describe, expect, it } from 'vitest';
import { readAppearance, resolveTheme, setAppearance, writeAppearance } from '../src/lib/theme';

const store = (value: string | null) =>
  ({ getItem: () => value, setItem: () => {} }) as unknown as Storage;

describe('resolveTheme', () => {
  it('follows the system preference', () => {
    expect(resolveTheme('system', true)).toBe('dark');
    expect(resolveTheme('system', false)).toBe('light');
  });
  it('lets an explicit choice win', () => {
    expect(resolveTheme('light', true)).toBe('light');
    expect(resolveTheme('dark', false)).toBe('dark');
  });
});

describe('readAppearance', () => {
  it('defaults to system', () => {
    expect(readAppearance(null)).toBe('system');
    expect(readAppearance(store(null))).toBe('system');
    expect(readAppearance(store('purple'))).toBe('system');
  });
  it('survives storage that throws', () => {
    const broken = { getItem: () => { throw new Error('blocked'); } } as unknown as Storage;
    expect(readAppearance(broken)).toBe('system');
  });
  it('reads a stored value', () => {
    expect(readAppearance(store('dark'))).toBe('dark');
  });
});

describe('writeAppearance', () => {
  it('stores under wn:appearance and ignores throwing storage', () => {
    const seen: string[] = [];
    writeAppearance({ setItem: (k: string, v: string) => seen.push(k, v) } as unknown as Storage, 'light');
    expect(seen).toEqual(['wn:appearance', 'light']);
    expect(() => writeAppearance({ setItem: () => { throw new Error('full'); } } as unknown as Storage, 'dark')).not.toThrow();
  });
});

describe('setAppearance', () => {
  it('stores the choice, then tells the page to re-apply the theme', () => {
    const order: string[] = [];
    const storage = { setItem: (k: string, v: string) => order.push(`${k}=${v}`) } as unknown as Storage;
    const target = new EventTarget();
    target.addEventListener('wn:appearance', () => order.push('event'));
    setAppearance(storage, 'dark', target);
    expect(order).toEqual(['wn:appearance=dark', 'event']);
  });
  it('still dispatches when storage is blocked', () => {
    const target = new EventTarget();
    let fired = false;
    target.addEventListener('wn:appearance', () => { fired = true; });
    setAppearance({ setItem: () => { throw new Error('blocked'); } } as unknown as Storage, 'light', target);
    expect(fired).toBe(true);
  });
});
