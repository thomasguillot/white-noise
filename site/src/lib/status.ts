export const LOADING_MESSAGE = 'Loading the sound';
export const LOADING_DELAY_MS = 300;

export interface StatusInput {
  error: string | null;
  playing: boolean;
  loading: boolean;
  lockMessage: string;
}

export function statusText({ error, playing, loading, lockMessage }: StatusInput): string {
  if (error) return error;
  if (playing) return lockMessage;
  return loading ? LOADING_MESSAGE : '';
}
