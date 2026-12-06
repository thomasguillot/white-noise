export const EASE_OUT = 'cubic-bezier(0.23, 1, 0.32, 1)';
export const TICK_IN_MS = 180;
export const TICK_OUT_MS = 120;

export function tickInFrames(reduced: boolean): Keyframe[] {
  if (reduced) return [{ opacity: 0 }, { opacity: 1 }];
  return [
    { opacity: 0, filter: 'blur(2px)', translate: '0 4px' },
    { opacity: 1, filter: 'blur(0)', translate: '0 0' },
  ];
}

export function tickOutFrames(): Keyframe[] {
  return [{ opacity: 1 }, { opacity: 0 }];
}

export type TextChange = 'none' | 'in' | 'out';

export function textChange(shown: string, next: string): TextChange {
  if (shown === next) return 'none';
  return next === '' ? 'out' : 'in';
}

export function fromPointer(event: { detail: number }): boolean {
  return event.detail > 0;
}
