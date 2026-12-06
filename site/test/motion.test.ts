import { describe, expect, it } from 'vitest';
import { fromPointer, textChange, tickInFrames, tickOutFrames } from '../src/lib/motion';

describe('tickInFrames', () => {
  it('fades in from a 2px blur and a 4px drop', () => {
    expect(tickInFrames(false)).toEqual([
      { opacity: 0, filter: 'blur(2px)', translate: '0 4px' },
      { opacity: 1, filter: 'blur(0)', translate: '0 0' },
    ]);
  });
  it('keeps only the fade under reduced motion', () => {
    expect(tickInFrames(true)).toEqual([{ opacity: 0 }, { opacity: 1 }]);
  });
});

describe('tickOutFrames', () => {
  it('leaves with opacity only', () => {
    expect(tickOutFrames()).toEqual([{ opacity: 1 }, { opacity: 0 }]);
  });
});

describe('textChange', () => {
  it('does nothing when the text is unchanged', () => {
    expect(textChange('', '')).toBe('none');
    expect(textChange('Screen will stay on', 'Screen will stay on')).toBe('none');
  });
  it('ticks in new text, from empty or from other text', () => {
    expect(textChange('', 'Loading the sound')).toBe('in');
    expect(textChange('Loading the sound', 'Couldn’t load the sound.')).toBe('in');
  });
  it('fades out when the text clears', () => {
    expect(textChange('Screen will stay on', '')).toBe('out');
  });
});

describe('fromPointer', () => {
  it('is true for a pointer click', () => {
    expect(fromPointer({ detail: 1 })).toBe(true);
  });
  it('is false for a click synthesized by Enter or Space', () => {
    expect(fromPointer({ detail: 0 })).toBe(false);
  });
});
