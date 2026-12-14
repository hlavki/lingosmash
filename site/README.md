# The LingoSmash website

An [Astro](https://astro.build) site, published on GitHub Pages at https://hlavki.github.io/lingosmash/ by
`.github/workflows/pages.yml` (once the repository is public and Settings > Pages > Source is
"GitHub Actions").

```console
npm ci            # once
npm run dev       # http://localhost:4321/lingosmash/ while editing
npm run build     # dist/
```

- `src/layouts/Base.astro`: head, theme, header, footer. The theme follows the system (light or dark) through
  `data-theme`, which the brand's colour tokens use.
- `src/pages/index.astro`: the page.
- `src/styles/site.css`: the layout; colours only through the tokens of `branding/colors.css`.

The logo, symbol and colours are imported from `../branding` (see its README), their only copy; the
wordmark is inlined so that it takes the theme's colour, ink on light and white on dark. The copy follows
the brand's voice: brief, plain-spoken, nothing claimed that the program does not do.

A custom domain: set `site` in `astro.config.mjs` to it, remove `base`, and add it in Settings > Pages.
