import { describe, expect, it } from 'vitest';
import { hintFor, sectionFromIntersections } from '../src/lib/hint';

describe('hintFor', () => {
  it('points down to the Android section from the player', () => {
    expect(hintFor('player')).toEqual({ label: 'Android app', target: 'android' });
  });
  it('points back up to the player from the Android section', () => {
    expect(hintFor('android')).toEqual({ label: 'Web app', target: 'player' });
  });
});

describe('sectionFromIntersections', () => {
  it('keeps the current section when nothing changed', () => {
    expect(sectionFromIntersections([], 'android')).toBe('android');
  });
  it('switches to the section that started intersecting', () => {
    expect(sectionFromIntersections([{ id: 'android', isIntersecting: true }], 'player')).toBe('android');
    expect(sectionFromIntersections([{ id: 'player', isIntersecting: true }], 'android')).toBe('player');
  });
  it('ignores sections that stopped intersecting', () => {
    expect(sectionFromIntersections([{ id: 'player', isIntersecting: false }], 'player')).toBe('player');
  });
});
