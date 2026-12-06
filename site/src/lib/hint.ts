export type Section = 'player' | 'android';

export interface Hint {
  target: Section;
}

export function hintFor(section: Section): Hint {
  return section === 'player' ? { target: 'android' } : { target: 'player' };
}

export function sectionFromIntersections(entries: { id: string; isIntersecting: boolean }[], current: Section): Section {
  let next = current;
  for (const { id, isIntersecting } of entries) {
    if (isIntersecting && (id === 'player' || id === 'android')) next = id;
  }
  return next;
}
