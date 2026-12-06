import { spawnSync } from 'node:child_process';
import { readdirSync, statSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const EXPECTED_SAMPLES = 1440000;
const CHANNELS = 2;
const MAX_TRUE_PEAK = -1;
const MAX_BYTES = 600 * 1024;
const KEYS = ['white', 'pink', 'brown'];
const dir = join(dirname(fileURLToPath(import.meta.url)), 'loops');

function ffmpeg(args, encoding) {
  const r = spawnSync('ffmpeg', ['-hide_banner', '-nostdin', ...args], { encoding, maxBuffer: 1 << 30 });
  if (r.status !== 0) throw new Error(`ffmpeg failed: ${r.stderr}`);
  return r;
}

function decode(path) {
  const buf = ffmpeg(['-v', 'error', '-i', path, '-f', 'f32le', '-ac', String(CHANNELS), '-'], null).stdout;
  return new Float32Array(buf.buffer, buf.byteOffset, buf.byteLength / 4);
}

function loudness(path) {
  const log = ffmpeg(['-i', path, '-af', 'ebur128=peak=true', '-f', 'null', '-'], 'utf8').stderr;
  const summary = log.slice(log.lastIndexOf('Summary:'));
  return {
    lufs: Number(/I:\s+(-?[\d.]+) LUFS/.exec(summary)[1]),
    truePeak: Number(/Peak:\s+(-?[\d.]+) dBFS/.exec(summary)[1]),
  };
}

function seamRatio(pcm, samples) {
  let seam = 0;
  const diffs = [];
  for (let ch = 0; ch < CHANNELS; ch++) {
    const at = (i) => pcm[(i % samples) * CHANNELS + ch];
    seam = Math.max(seam, Math.abs(at(0) - at(samples - 1)));
    for (let i = 0; i < samples * 2 - 1; i++) diffs.push(Math.abs(at(i + 1) - at(i)));
  }
  diffs.sort((a, b) => a - b);
  return seam / diffs[Math.floor(diffs.length * 0.999)];
}

let failed = false;
const extra = readdirSync(dir).filter((f) => f.endsWith('.m4a') && !KEYS.includes(f.slice(0, -4)));
if (extra.length) {
  console.log(`FAIL unexpected loops: ${extra.join(', ')}`);
  failed = true;
}
for (const key of KEYS) {
  const path = join(dir, `${key}.m4a`);
  const pcm = decode(path);
  const samples = pcm.length / CHANNELS;
  const ratio = seamRatio(pcm, samples);
  const { lufs, truePeak } = loudness(path);
  const bytes = statSync(path).size;
  const ok = samples === EXPECTED_SAMPLES && ratio <= 1 && truePeak <= MAX_TRUE_PEAK && bytes <= MAX_BYTES;
  failed ||= !ok;
  console.log(
    `${ok ? 'PASS' : 'FAIL'} ${key}: ${samples} samples/ch, seam ratio ${ratio.toFixed(3)}, ${lufs.toFixed(1)} LUFS, ${truePeak.toFixed(1)} dBTP, ${(bytes / 1024).toFixed(0)} KB`,
  );
}
process.exit(failed ? 1 : 0);
