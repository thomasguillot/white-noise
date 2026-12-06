export type Appearance = 'system' | 'light' | 'dark';

export const APPEARANCE_KEY = 'wn:appearance';

const VALID: readonly string[] = ['system', 'light', 'dark'];

export function resolveTheme(pref: Appearance, prefersDark: boolean): 'light' | 'dark' {
  if (pref === 'system') return prefersDark ? 'dark' : 'light';
  return pref;
}

export function readAppearance(storage: Storage | null): Appearance {
  try {
    const value = storage?.getItem(APPEARANCE_KEY);
    return value && VALID.includes(value) ? (value as Appearance) : 'system';
  } catch {
    return 'system';
  }
}

export function writeAppearance(storage: Storage | null, appearance: Appearance): void {
  try {
    storage?.setItem(APPEARANCE_KEY, appearance);
  } catch {}
}

export const APPEARANCE_EVENT = 'wn:appearance';

export function setAppearance(storage: Storage | null, appearance: Appearance, target: EventTarget): void {
  writeAppearance(storage, appearance);
  target.dispatchEvent(new Event(APPEARANCE_EVENT));
}
