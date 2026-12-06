import { describe, expect, it } from 'vitest';
import { injectPrecache, versionOf } from '../scripts/sw-precache.mjs';

const bytes = (text: string) => new TextEncoder().encode(text);
const source = "const VERSION = 'dev';\nconst BUILD_ASSETS = [];\n";

describe('injectPrecache', () => {
  it('writes the hashed assets and the version into the worker', () => {
    const out = injectPrecache(source, ['/_astro/a.css', '/_astro/b.js'], 'abc123');
    expect(out).toContain("const VERSION = 'abc123';");
    expect(out).toContain('const BUILD_ASSETS = ["/_astro/a.css","/_astro/b.js"];');
  });
  it('refuses a worker without its markers', () => {
    expect(() => injectPrecache('self.x = 1;', [], 'v')).toThrow();
  });
});

describe('versionOf', () => {
  it('changes when any file changes', () => {
    const a = versionOf([['/index.html', bytes('one')]]);
    const b = versionOf([['/index.html', bytes('two')]]);
    expect(a).not.toBe(b);
    expect(a).toBe(versionOf([['/index.html', bytes('one')]]));
  });
});
