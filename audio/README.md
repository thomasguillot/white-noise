# Audio loops

Three pre-rendered noise loops, shared by the Android app and the web player: `loops/white.m4a`, `loops/pink.m4a`, `loops/brown.m4a`.

Each file is AAC-LC, 48 kHz, stereo, 128 kbps, exactly 30 s (1 440 000 samples per channel after decode), at -20 LUFS integrated with a true peak below -1 dBTP. The loop point is seamless: the last 0.5 s is crossfaded (equal power) into the start before encoding.

## Regenerate

```
node audio/generate.mjs
```

Needs Node 22 and `ffmpeg` on PATH. Seeds are fixed, so the output is reproducible.

## Verify

```
node audio/verify.mjs
node --test audio/test/*.test.mjs
```

`verify.mjs` decodes every file and checks the sample count, the seam (the jump from the last sample to the first, relative to the 99.9th percentile sample-to-sample step), loudness, true peak and size. It exits non-zero on failure.

## Gapless encoding

ffmpeg's AAC encoder adds 1024 samples of priming and pads the last frame, and it treats the start and end of the input as edges, which leaves a small click at the loop point. The generator avoids both:

1. The loop is encoded with 2048 samples of its own end before it and 2048 of its start after it, so the encoder sees continuous audio across the seam.
2. The mp4 edit list (`elst`) and the movie and track durations are then rewritten so decoders skip the priming plus the 2048 context samples and stop after exactly 1 440 000 samples. The movie and media timescales are both 48 000, so these values are sample counts. The patch walks the box headers and throws if the encoder output has other versions, entry counts or timescales.

The leading skip is 3072 samples, below four AAC frames. Media3's mp4 parser only turns a single edit into sample-exact encoder delay and padding when the edit starts less than four frames in, so a larger context would drop ExoPlayer to frame-granular trimming.

Tested with ffmpeg, Core Audio and Chrome (all report exactly 1 440 000 samples at 48 kHz), and played on an Android 17 emulator. Firefox and Safari decoding have not been checked yet.

## Loudness

All three loops are set to -20 LUFS. The gain is measured on the float render, then corrected once against the encoded file, because AAC low-passes the white noise and lowers its loudness slightly. If any loop would exceed -1 dBTP at the target, the target drops for all three together.
