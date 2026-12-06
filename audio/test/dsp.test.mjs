import test from 'node:test';
import assert from 'node:assert/strict';
import { mulberry32, brownGen, biquad, loopWithCrossfade } from '../lib/dsp.mjs';

const take = (gen, n) => Array.from({ length: n }, gen);

test('mulberry32 is deterministic', () => {
  const a = take(mulberry32(42), 1000);
  const b = take(mulberry32(42), 1000);
  const c = take(mulberry32(43), 1000);
  assert.deepEqual(a, b);
  assert.notDeepEqual(a, c);
});

test('loopWithCrossfade returns exact length', () => {
  const raw = Float32Array.from(take(mulberry32(1), 48000 + 4800));
  assert.equal(loopWithCrossfade(raw, 48000, 4800).length, 48000);
});

test('loop seam is continuous', () => {
  const length = 48000;
  const fade = 4800;
  const g = brownGen(mulberry32(7));
  const raw = Float32Array.from({ length: length + fade }, g);
  const out = loopWithCrossfade(raw, length, fade);
  const diffs = Array.from({ length: length - 1 }, (_, i) => Math.abs(out[i + 1] - out[i])).sort((a, b) => a - b);
  const p999 = diffs[Math.floor(diffs.length * 0.999)];
  assert.ok(Math.abs(out[length - 1] - out[0]) <= p999);
});

test('lowpass attenuates', () => {
  const sr = 48000;
  const f = biquad('lowpass', 3000, 0.707, 0, sr);
  const rms = (xs) => Math.sqrt(xs.reduce((s, x) => s + x * x, 0) / xs.length);
  const input = Array.from({ length: 10000 }, (_, i) => Math.sin((2 * Math.PI * 12000 * i) / sr));
  const output = input.map(f);
  assert.ok(rms(output.slice(1000)) < 0.1 * rms(input.slice(1000)));
});
