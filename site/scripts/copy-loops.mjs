import { copyFile, mkdir, readdir } from 'node:fs/promises';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const from = join(root, '..', 'audio', 'loops');
const to = join(root, 'public', 'audio');

await mkdir(to, { recursive: true });
for (const file of await readdir(from)) {
  if (file.endsWith('.m4a')) await copyFile(join(from, file), join(to, file));
}
