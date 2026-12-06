import { createHash } from 'node:crypto';
import { readdir, readFile, writeFile } from 'node:fs/promises';
import { join, relative, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const ASSETS_MARKER = 'const BUILD_ASSETS = [];';
const VERSION_MARKER = "const VERSION = 'dev';";

export function injectPrecache(source, assets, version) {
  if (!source.includes(ASSETS_MARKER) || !source.includes(VERSION_MARKER)) {
    throw new Error('sw.js is missing its precache markers');
  }
  return source
    .replace(ASSETS_MARKER, `const BUILD_ASSETS = ${JSON.stringify(assets)};`)
    .replace(VERSION_MARKER, `const VERSION = '${version}';`);
}

export function versionOf(entries) {
  const hash = createHash('sha256');
  for (const [path, bytes] of entries) hash.update(path).update(bytes);
  return hash.digest('hex').slice(0, 12);
}

async function walk(dir) {
  const out = [];
  for (const entry of await readdir(dir, { withFileTypes: true })) {
    const path = join(dir, entry.name);
    if (entry.isDirectory()) out.push(...(await walk(path)));
    else out.push(path);
  }
  return out;
}

export function swPrecache() {
  return {
    name: 'wn-sw-precache',
    hooks: {
      'astro:build:done': async ({ dir }) => {
        const root = fileURLToPath(dir);
        const swPath = join(root, 'sw.js');
        const files = (await walk(root)).filter((f) => f !== swPath).sort();
        const urls = files.map((f) => '/' + relative(root, f).split(sep).join('/'));
        const assets = urls.filter((u) => u.startsWith('/_astro/'));
        const entries = await Promise.all(files.map(async (f, i) => [urls[i], await readFile(f)]));
        const source = await readFile(swPath, 'utf8');
        await writeFile(swPath, injectPrecache(source, assets, versionOf([...entries, ['/sw.js', source]])));
      },
    },
  };
}
