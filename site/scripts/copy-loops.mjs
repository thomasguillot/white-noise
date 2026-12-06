import { copyFile, mkdir, readdir, rm } from 'node:fs/promises';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const from = join(root, '..', 'audio', 'loops');
const to = join(root, 'public', 'audio');

await mkdir(to, { recursive: true });
const loops = (await readdir(from)).filter((file) => file.endsWith('.m4a'));
for (const file of await readdir(to)) {
  if (file.endsWith('.m4a') && !loops.includes(file)) await rm(join(to, file));
}
for (const file of loops) await copyFile(join(from, file), join(to, file));
