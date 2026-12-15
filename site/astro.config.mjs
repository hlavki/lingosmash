// The LingoSmash website, published on GitHub Pages (.github/workflows/pages.yml).
import { defineConfig } from 'astro/config';

export default defineConfig({
  // the custom domain of the GitHub Pages site (Settings > Pages): served at its root, so no base; the
  // project address https://hlavki.github.io/lingosmash/ redirects here
  site: 'https://lingosmash.app',
  // the brand assets are imported from ../branding, their only copy, also by the dev server
  vite: { server: { fs: { allow: ['..'] } } },
});
