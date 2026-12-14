// The LingoSmash website, published on GitHub Pages (.github/workflows/pages.yml).
import { defineConfig } from 'astro/config';

export default defineConfig({
  // a project site: https://hlavki.github.io/lingosmash/; with a custom domain, set site to it and drop base
  site: 'https://hlavki.github.io',
  base: '/lingosmash',
  // the brand assets are imported from ../branding, their only copy, also by the dev server
  vite: { server: { fs: { allow: ['..'] } } },
});
