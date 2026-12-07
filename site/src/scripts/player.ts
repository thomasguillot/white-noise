import { createEngine } from '../lib/engine';
import { loadSettings, saveSettings, SOUNDS, TIMERS, stepTimer, type Sound, type TimerMinutes } from '../lib/settings';
import { EASE_OUT, fromPointer, textChange, TICK_IN_MS, TICK_OUT_MS, tickInFrames, tickOutFrames } from '../lib/motion';
import { LOADING_DELAY_MS, statusText } from '../lib/status';
import { readAppearance, setAppearance, type Appearance } from '../lib/theme';
import { formatCountdown } from '../lib/timer';
import { createScreenLock } from '../lib/wakelock';

const storage = (() => {
  try {
    return window.localStorage;
  } catch {
    return null;
  }
})();

const key = document.querySelector<HTMLButtonElement>('[data-key]')!;
const lcd = document.querySelector<HTMLElement>('[data-lcd]')!;
const countdown = document.querySelector<HTMLElement>('[data-countdown]')!;
const status = document.querySelector<HTMLElement>('[data-status]')!;
const dialog = document.querySelector<HTMLDialogElement>('[data-settings]')!;
const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)');

function tickIn(element: HTMLElement): Animation {
  return element.animate(tickInFrames(reducedMotion.matches), { duration: TICK_IN_MS, easing: EASE_OUT });
}

const settings = loadSettings(storage);

const engine = createEngine({
  createContext: () => new AudioContext({ latencyHint: 'playback' }),
  fetchLoop: async (sound) => {
    const response = await fetch(`/audio/${sound}.m4a`);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    return response.arrayBuffer();
  },
  now: () => Date.now(),
});

let pending = false;
let loading = false;
let loadingTimer: ReturnType<typeof setTimeout> | undefined;
let attempt = 0;
const screenLock = createScreenLock('wakeLock' in navigator ? navigator.wakeLock : undefined, () => engine.state.playing);
let lockMessage = '';
let tick: ReturnType<typeof setInterval> | undefined;

function soundLabel(sound: Sound): string {
  return SOUNDS.find((s) => s.key === sound)?.label ?? 'White Noise';
}

const LOCK_MESSAGES = {
  held: 'Screen will stay on',
  unsupported: 'This browser can’t keep the screen on',
  failed: 'Couldn’t keep the screen on',
} as const;

async function keepAwake() {
  const result = await screenLock.acquire();
  if (result === 'stale') return;
  lockMessage = LOCK_MESSAGES[result];
  render();
}

function letSleep() {
  screenLock.release();
  lockMessage = '';
}

function updateCountdown() {
  const { playing, end } = engine.state;
  if (!playing || end === null) return;
  countdown.textContent = formatCountdown(end - Date.now());
}

let statusShown = '';
let statusMotion: Animation | undefined;

function showStatus(text: string) {
  const change = textChange(statusShown, text);
  if (change === 'none') return;
  statusShown = text;
  statusMotion?.cancel();
  if (change === 'in') {
    status.textContent = text;
    statusMotion = tickIn(status);
    return;
  }
  const motion = status.animate(tickOutFrames(), { duration: TICK_OUT_MS, easing: EASE_OUT, fill: 'forwards' });
  statusMotion = motion;
  motion.finished.then(
    () => {
      if (statusMotion !== motion) return;
      status.textContent = '';
      motion.cancel();
      statusMotion = undefined;
    },
    () => {},
  );
}

function render() {
  const { playing, end, error } = engine.state;
  const down = playing || pending;
  key.setAttribute('aria-pressed', String(down));
  key.setAttribute('aria-label', down ? 'Pause' : 'Play');

  const timing = playing && end !== null;
  lcd.toggleAttribute('data-on', timing);
  lcd.toggleAttribute('data-unset', !timing && settings.timer === null);
  if (timing) {
    updateCountdown();
    tick ??= setInterval(updateCountdown, 250);
  } else {
    clearInterval(tick);
    tick = undefined;
  }

  showStatus(statusText({ error, playing, loading, lockMessage }));

  if ('mediaSession' in navigator) {
    navigator.mediaSession.playbackState = playing ? 'playing' : 'paused';
  }
}

let wasPlaying = false;
engine.subscribe(() => {
  const { playing } = engine.state;
  if (playing && !wasPlaying) {
    void keepAwake();
    if ('mediaSession' in navigator) {
      navigator.mediaSession.metadata = new MediaMetadata({ title: 'White Noise', artist: soundLabel(settings.sound) });
    }
  }
  if (!playing && wasPlaying) letSleep();
  wasPlaying = playing;
  render();
});

function start() {
  const mine = ++attempt;
  const minutes = settings.timer;
  pending = true;
  clearTimeout(loadingTimer);
  loadingTimer = setTimeout(() => {
    if (mine !== attempt || !pending) return;
    loading = true;
    render();
  }, LOADING_DELAY_MS);
  render();
  void engine.play(settings.sound, minutes).finally(() => {
    if (mine !== attempt) return;
    pending = false;
    clearTimeout(loadingTimer);
    loading = false;
    if (engine.state.playing && settings.timer !== minutes) engine.setTimer(settings.timer);
    render();
  });
}

function stop() {
  attempt++;
  pending = false;
  clearTimeout(loadingTimer);
  loading = false;
  engine.pause();
  render();
}

key.addEventListener('click', () => {
  if (engine.state.playing || pending) stop();
  else start();
});

if ('mediaSession' in navigator) {
  navigator.mediaSession.setActionHandler('play', () => {
    if (!engine.state.playing && !pending) start();
  });
  navigator.mediaSession.setActionHandler('pause', () => {
    if (engine.state.playing || pending) stop();
  });
}

document.addEventListener('visibilitychange', () => {
  if (document.visibilityState !== 'visible') return;
  void engine.recover().then(() => {
    if (engine.state.playing && !screenLock.held) void keepAwake();
  });
});

type Handler = (value: string) => void;

function radioGroup(name: string, initial: string, onChange: Handler) {
  const group = dialog.querySelector<HTMLElement>(`[data-group="${name}"]`)!;
  const radios = [...group.querySelectorAll<HTMLButtonElement>('[role="radio"]')];

  const check = (value: string) => {
    for (const radio of radios) {
      const on = radio.dataset.value === value;
      radio.setAttribute('aria-checked', String(on));
      radio.tabIndex = on ? 0 : -1;
    }
  };
  check(initial);

  const choose = (radio: HTMLButtonElement) => {
    const value = radio.dataset.value!;
    if (radio.getAttribute('aria-checked') === 'true') return;
    check(value);
    onChange(value);
  };

  group.addEventListener('click', (event) => {
    const radio = (event.target as Element).closest<HTMLButtonElement>('[role="radio"]');
    if (radio) choose(radio);
  });

  group.addEventListener('keydown', (event) => {
    const step = { ArrowRight: 1, ArrowDown: 1, ArrowLeft: -1, ArrowUp: -1 }[event.key];
    const current = radios.indexOf(event.target as HTMLButtonElement);
    if (step === undefined && event.key !== 'Home' && event.key !== 'End') return;
    if (current === -1) return;
    event.preventDefault();
    const next =
      event.key === 'Home' ? 0
      : event.key === 'End' ? radios.length - 1
      : (current + step! + radios.length) % radios.length;
    radios[next].focus();
    choose(radios[next]);
  });
}

radioGroup('sound', settings.sound, (value) => {
  settings.sound = value as Sound;
  saveSettings(storage, { sound: settings.sound });
  engine.setSound(settings.sound);
  if (engine.state.playing && 'mediaSession' in navigator) {
    navigator.mediaSession.metadata = new MediaMetadata({ title: 'White Noise', artist: soundLabel(settings.sound) });
  }
});

const timerValue = dialog.querySelector<HTMLElement>('[data-timer-value]')!;
const timerText = timerValue.querySelector<HTMLElement>('[data-timer-text]')!;
const timerSteps = [...dialog.querySelectorAll<HTMLButtonElement>('[data-timer-step]')];

function renderTimer() {
  const index = TIMERS.findIndex((t) => t.minutes === settings.timer);
  const label = TIMERS[index].label;
  timerText.textContent = label;
  timerValue.setAttribute('aria-valuenow', String(index));
  timerValue.setAttribute('aria-valuetext', label);
  for (const button of timerSteps) {
    const atEnd = button.dataset.timerStep === '1' ? index === TIMERS.length - 1 : index === 0;
    button.setAttribute('aria-disabled', String(atEnd));
  }
}

function setTimer(next: TimerMinutes) {
  if (next === settings.timer) return;
  settings.timer = next;
  saveSettings(storage, { timer: next });
  engine.setTimer(next);
  renderTimer();
  render();
}

let timerMotion: Animation | undefined;

for (const button of timerSteps) {
  button.addEventListener('click', (event) => {
    const before = settings.timer;
    setTimer(stepTimer(settings.timer, button.dataset.timerStep === '1' ? 1 : -1));
    if (settings.timer === before || !fromPointer(event) || timerMotion?.playState === 'running') return;
    timerMotion = tickIn(timerText);
  });
}

timerValue.addEventListener('keydown', (event) => {
  if (event.altKey || event.metaKey || event.ctrlKey) return;
  const target =
    event.key === 'ArrowUp' || event.key === 'ArrowRight' ? stepTimer(settings.timer, 1)
    : event.key === 'ArrowDown' || event.key === 'ArrowLeft' ? stepTimer(settings.timer, -1)
    : event.key === 'Home' ? TIMERS[0].minutes
    : event.key === 'End' ? TIMERS[TIMERS.length - 1].minutes
    : undefined;
  if (target === undefined) return;
  event.preventDefault();
  setTimer(target);
});

renderTimer();

radioGroup('appearance', readAppearance(storage), (value) => {
  setAppearance(storage, value as Appearance, window);
});

document.querySelector<HTMLButtonElement>('[data-open-settings]')!.addEventListener('click', (event) => {
  dialog.classList.toggle('no-motion', !fromPointer(event));
  dialog.showModal();
});
dialog.querySelector<HTMLButtonElement>('[data-close-settings]')!.addEventListener('click', (event) => {
  dialog.classList.toggle('no-motion', !fromPointer(event));
  dialog.close();
});
dialog.addEventListener('keydown', (event) => {
  if (event.key === 'Escape') dialog.classList.add('no-motion');
});
dialog.addEventListener('pointerdown', () => dialog.classList.remove('no-motion'));

for (const grip of dialog.querySelectorAll<HTMLElement>('[data-sheet-grip]')) {
  grip.addEventListener('pointerdown', (event) => {
    if (event.button !== 0 || (event.target as Element).closest('button')) return;
    const startY = event.clientY;
    let lastY = startY;
    let lastT = event.timeStamp;
    let velocity = 0;
    grip.setPointerCapture(event.pointerId);
    dialog.toggleAttribute('data-dragging', true);
    const move = (e: PointerEvent) => {
      const dy = e.clientY - startY;
      const dt = e.timeStamp - lastT;
      if (dt > 0) velocity = (e.clientY - lastY) / dt;
      lastY = e.clientY;
      lastT = e.timeStamp;
      dialog.style.translate = `0 ${dy > 0 ? dy : -Math.sqrt(-dy) * 2}px`;
    };
    const end = (e: PointerEvent) => {
      grip.removeEventListener('pointermove', move);
      grip.removeEventListener('pointerup', end);
      grip.removeEventListener('pointercancel', end);
      const dy = e.clientY - startY;
      dialog.removeAttribute('data-dragging');
      dialog.style.removeProperty('translate');
      if (e.type === 'pointerup' && (dy > dialog.offsetHeight / 4 || (dy > 24 && velocity > 0.5))) dialog.close();
    };
    grip.addEventListener('pointermove', move);
    grip.addEventListener('pointerup', end);
    grip.addEventListener('pointercancel', end);
  });
}
dialog.addEventListener('click', (event) => {
  if (event.target !== dialog) return;
  const r = dialog.getBoundingClientRect();
  const outside = event.clientX < r.left || event.clientX > r.right || event.clientY < r.top || event.clientY > r.bottom;
  if (outside) dialog.close();
});

render();

if (import.meta.env.PROD && 'serviceWorker' in navigator) {
  void navigator.serviceWorker.register('/sw.js').catch(() => {});
}
