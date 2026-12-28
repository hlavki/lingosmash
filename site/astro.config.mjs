// The LingoSmash website, published on GitHub Pages (.github/workflows/pages.yml).
import { defineConfig } from 'astro/config';

// The brand font's subset for Nüshu also claims the Chinese and Japanese full stop and 一, without having their
// letters: with it, a page in either language would fetch a file that draws nothing.
const withoutNushu = {
  name: 'without-nushu',
  enforce: 'pre',
  transform(css, id) {
    if (!id.endsWith('/google-sans-flex/rond.css')) return;
    const rest = css.replace(/@font-face \{[^}]*-nushu-[^}]*\}/, '');
    if (rest === css) throw new Error('no Nüshu subset in rond.css: is this plugin still needed?');
    return rest;
  },
};

export default defineConfig({
  // the custom domain of the GitHub Pages site (Settings > Pages): served at its root, so no base; the
  // project address https://hlavki.github.io/lingosmash/ redirects here
  site: 'https://lingosmash.app',
  // the brand assets are imported from ../branding, their only copy, also by the dev server
  vite: { plugins: [withoutNushu], server: { fs: { allow: ['..'] } } },
});
