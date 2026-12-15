# The LingoSmash website

An [Astro](https://astro.build) site, published on GitHub Pages at https://lingosmash.app/ by
`.github/workflows/pages.yml` (Settings > Pages: Source "GitHub Actions", custom domain `lingosmash.app`;
https://hlavki.github.io/lingosmash/ redirects there).

```console
npm ci            # once
npm run dev       # http://localhost:4321/ while editing
npm run build     # dist/
```

- `src/layouts/Base.astro`: head, theme, header, footer. The theme follows the system (light or dark) through
  `data-theme`, which the brand's colour tokens use.
- `src/pages/index.astro`: the page.
- `src/styles/site.css`: the layout; colours only through the tokens of `branding/colors.css`.

The logo, symbol and colours are imported from `../branding` (see its README), their only copy; the
wordmark is inlined so that it takes the theme's colour, ink on light and white on dark. The copy follows
the brand's voice: brief, plain-spoken, nothing claimed that the program does not do.

The domain's DNS: A records `185.199.108.153` to `.111.153` and AAAA `2606:50c0:8000::153` to `8003::153` for
`lingosmash.app` (GitHub Pages), `www` a CNAME of it; `.app` is HTTPS only (HSTS preloaded), so the site loads
once GitHub's certificate for the domain is there. Another domain: set `site` in `astro.config.mjs` to it and
change it in Settings > Pages.

Google Search Console owns the site through the `google-site-verification` meta tag in `Base.astro`: without
it, the site is no longer verified there. Visits are counted by Umami at https://umami.fadebox.io, whose script
`Base.astro` loads.
