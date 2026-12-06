export type Section = 'player' | 'android';

export interface Hint {
  label: string;
  target: Section;
}

export function hintFor(section: Section): Hint {
  return section === 'player' ? { label: 'Android app', target: 'android' } : { label: 'Web app', target: 'player' };
}

export function sectionFromIntersections(entries: { id: string; isIntersecting: boolean }[], current: Section): Section {
  let next = current;
  for (const { id, isIntersecting } of entries) {
    if (isIntersecting && (id === 'player' || id === 'android')) next = id;
  }
  return next;
}
