import { spawnSync } from 'node:child_process';
import { mkdtempSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { mulberry32, whiteGen, pinkGen, brownGen, biquad, loopWithCrossfade } from './lib/dsp.mjs';

const SAMPLE_RATE = 48000;
const LENGTH = SAMPLE_RATE * 30;
const FADE = SAMPLE_RATE / 2;
const TARGET_LUFS = -20;
const MAX_TRUE_PEAK = -1;
const CONTEXT = 3072;
const PCM_INPUT = (path) => ['-f', 'f32le', '-ar', String(SAMPLE_RATE), '-ac', '2', '-i', path];

const SOUNDS = {
  brown: { seed: 1001, source: brownGen, chain: () => [biquad('lowpass', 3000, 0.707, 0, SAMPLE_RATE)] },
  pink: { seed: 2002, source: pinkGen, chain: () => [biquad('lowpass', 6000, 0.707, 0, SAMPLE_RATE)] },
  white: { seed: 3003, source: whiteGen, chain: () => [] },
  fan: {
    seed: 4004,
    source: brownGen,
    chain: () => [
      biquad('highpass', 60, 0.707, 0, SAMPLE_RATE),
      biquad('lowpass', 900, 1.2, 0, SAMPLE_RATE),
      biquad('peaking', 180, 3, 6, SAMPLE_RATE),
    ],
  },
};

function renderChannel(sound, channel) {
  const rand = mulberry32(sound.seed + channel);
  const next = sound.source(rand);
  const filters = sound.chain();
  const raw = new Float32Array(LENGTH + FADE);
  for (let i = 0; i < raw.length; i++) raw[i] = filters.reduce((x, f) => f(x), next());
  const out = loopWithCrossfade(raw, LENGTH, FADE);
  let peak = 0;
  for (const v of out) peak = Math.max(peak, Math.abs(v));
  for (let i = 0; i < out.length; i++) out[i] = (out[i] / peak) * 0.9;
  return out;
}

function interleave(left, right) {
  const out = new Float32Array(left.length * 2);
  for (let i = 0; i < left.length; i++) {
    out[2 * i] = left[i];
    out[2 * i + 1] = right[i];
  }
  return out;
}

function ffmpeg(args) {
  const r = spawnSync('ffmpeg', ['-hide_banner', '-nostdin', '-y', ...args], { encoding: 'utf8' });
  if (r.status !== 0) throw new Error(`ffmpeg failed:\n${r.stderr}`);
  return r.stderr;
}

function measure(inputArgs) {
  const log = ffmpeg([...inputArgs, '-af', 'ebur128=peak=true', '-f', 'null', '-']);
  const summary = log.slice(log.lastIndexOf('Summary:'));
  const lufs = Number(/I:\s+(-?[\d.]+) LUFS/.exec(summary)[1]);
  const truePeak = Number(/Peak:\s+(-?[\d.]+) dBFS/.exec(summary)[1]);
  return { lufs, truePeak };
}

function encode(pcm, gain, pcmPath, outPath) {
  const frames = pcm.length / 2;
  const wrapped = new Float32Array((frames + 2 * CONTEXT) * 2);
  for (let i = 0; i < wrapped.length; i++) {
    const frame = (Math.floor(i / 2) - CONTEXT + frames) % frames;
    wrapped[i] = pcm[frame * 2 + (i % 2)] * gain;
  }
  writeFileSync(pcmPath, Buffer.from(wrapped.buffer));
  ffmpeg([...PCM_INPUT(pcmPath), '-c:a', 'aac', '-b:a', '128k', '-ar', String(SAMPLE_RATE), '-ac', '2', '-movflags', '+faststart', outPath]);
  trimToLoop(outPath, frames);
}

function boxOffset(file, type, from = 0) {
  const at = file.indexOf(type, from, 'latin1');
  if (at < 0) throw new Error(`No ${type} box in encoded file`);
  return at + 4;
}

function trimToLoop(path, frames) {
  const file = readFileSync(path);
  const elst = boxOffset(file, 'elst');
  const primed = file.readUInt32BE(elst + 4 + 4 + 4);
  file.writeUInt32BE(frames, elst + 4 + 4);
  file.writeUInt32BE(primed + CONTEXT, elst + 4 + 4 + 4);
  file.writeUInt32BE(frames, boxOffset(file, 'mvhd') + 4 + 4 + 4 + 4);
  file.writeUInt32BE(frames, boxOffset(file, 'tkhd') + 4 + 4 + 4 + 4 + 4);
  writeFileSync(path, file);
}

const root = dirname(fileURLToPath(import.meta.url));
const outDir = join(root, 'loops');
mkdirSync(outDir, { recursive: true });
const work = mkdtempSync(join(tmpdir(), 'white-noise-'));

try {
  const rendered = {};
  for (const [key, sound] of Object.entries(SOUNDS)) {
    const pcm = interleave(renderChannel(sound, 0), renderChannel(sound, 1));
    const path = join(work, `${key}.f32`);
    writeFileSync(path, Buffer.from(pcm.buffer));
    rendered[key] = { pcm, path, ...measure(PCM_INPUT(path)) };
  }

  const target = Math.min(
    TARGET_LUFS,
    ...Object.values(rendered).map((r) => r.lufs + MAX_TRUE_PEAK - r.truePeak),
  );

  for (const [key, r] of Object.entries(rendered)) {
    const out = join(outDir, `${key}.m4a`);
    let gain = 10 ** ((target - r.lufs) / 20);
    for (let pass = 0; pass < 2; pass++) {
      encode(r.pcm, gain, join(work, `${key}.pcm`), out);
      const { lufs } = measure(['-i', out]);
      if (pass === 0) gain *= 10 ** ((target - lufs) / 20);
      else console.log(`${key}: ${lufs.toFixed(1)} LUFS`);
    }
  }
} finally {
  rmSync(work, { recursive: true, force: true });
}
