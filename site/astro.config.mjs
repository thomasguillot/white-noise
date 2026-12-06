import { defineConfig } from 'astro/config';
import tailwindcss from '@tailwindcss/vite';
import { swPrecache } from './scripts/sw-precache.mjs';

export default defineConfig({
  integrations: [swPrecache()],
  vite: { plugins: [tailwindcss()] },
});
