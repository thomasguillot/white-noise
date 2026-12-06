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
const CONTEXT = 2048;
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
  ffmpeg([...PCM_INPUT(pcmPath), '-c:a', 'aac', '-b:a', '128k', '-ar', String(SAMPLE_RATE), '-ac', '2', '-movie_timescale', String(SAMPLE_RATE), '-movflags', '+faststart', outPath]);
  trimToLoop(outPath, frames);
}

function findBox(file, path, start = 0, end = file.length) {
  const [type, ...rest] = path;
  let at = start;
  while (at + 8 <= end) {
    let size = file.readUInt32BE(at);
    let header = 8;
    if (size === 1) {
      size = Number(file.readBigUInt64BE(at + 8));
      header = 16;
    } else if (size === 0) {
      size = end - at;
    }
    if (file.toString('latin1', at + 4, at + 8) === type) {
      const body = at + header;
      return rest.length ? findBox(file, rest, body, at + size) : body;
    }
    at += size;
  }
  throw new Error(`No ${type} box in encoded file`);
}

function trimToLoop(path, frames) {
  const file = readFileSync(path);
  const expect = (body, offset, value, what) => {
    if (file.readUInt32BE(body + offset) !== value) throw new Error(`Unexpected ${what} in encoded file`);
  };
  const mvhd = findBox(file, ['moov', 'mvhd']);
  const tkhd = findBox(file, ['moov', 'trak', 'tkhd']);
  const mdhd = findBox(file, ['moov', 'trak', 'mdia', 'mdhd']);
  const elst = findBox(file, ['moov', 'trak', 'edts', 'elst']);
  if (file[mvhd] !== 0) throw new Error('Unexpected mvhd version in encoded file');
  if (file[tkhd] !== 0) throw new Error('Unexpected tkhd version in encoded file');
  if (file[mdhd] !== 0) throw new Error('Unexpected mdhd version in encoded file');
  if (file[elst] !== 0) throw new Error('Unexpected elst version in encoded file');
  expect(elst, 4, 1, 'elst entry count');
  expect(mvhd, 12, SAMPLE_RATE, 'movie timescale');
  expect(mdhd, 12, SAMPLE_RATE, 'media timescale');
  const primed = file.readUInt32BE(elst + 12);
  file.writeUInt32BE(frames, mvhd + 16);
  file.writeUInt32BE(frames, tkhd + 20);
  file.writeUInt32BE(frames, elst + 8);
  file.writeUInt32BE(primed + CONTEXT, elst + 12);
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
