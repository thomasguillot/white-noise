import { describe, expect, it } from 'vitest';
import { LOADING_MESSAGE, statusText } from '../src/lib/status';

const base = { error: null, playing: false, loading: false, lockMessage: '' };

describe('statusText', () => {
  it('is empty when idle', () => {
    expect(statusText(base)).toBe('');
  });
  it('says the sound is loading while a slow load is pending', () => {
    expect(statusText({ ...base, loading: true })).toBe(LOADING_MESSAGE);
  });
  it('drops the loading message once playback starts', () => {
    expect(statusText({ ...base, loading: true, playing: true, lockMessage: 'Screen will stay on' })).toBe('Screen will stay on');
    expect(statusText({ ...base, loading: true, playing: true })).toBe('');
  });
  it('replaces the loading message with the error when loading fails', () => {
    expect(statusText({ ...base, loading: true, error: 'Couldn’t load the sound.' })).toBe('Couldn’t load the sound.');
  });
});
