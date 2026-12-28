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
- `src/components/Home.astro`: the home page, in one language. `src/pages/index.astro` is English at the root,
  `src/pages/[lang]/index.astro` every other language at its own address: `/fr/`, `/de/`, `/sk/`, `/cs/`,
  `/sv/`, `/da/`, `/no/` (Bokmål), `/zh/` (Simplified Chinese), `/ja/`, `/ko/`.
- `src/components/Enterprise.astro`: the page for companies, in one language, at `/enterprise/`
  (`src/pages/enterprise.astro`) and `/fr/enterprise/` and so on (`src/pages/[lang]/enterprise.astro`). The footer and
  the home page's server section link to it: the header has no room for one more entry in French and German. What it
  says of the settings and the licence is in `../app/README.md` ("Settings an organisation sets") and
  `../ee/README.md`; a change there changes it too.
- `src/components/Diagrams.astro`, `Icon.astro`: the drawings both pages use. `src/links.ts`: the e-mail address.
- `src/i18n/`: the texts. `en.ts` is the source and the shape of every language, `fr.ts` and the others translate
  it, `languages.ts` lists the languages (folder, BCP 47 tag, the language's own name). `index.ts` compares each
  translation with the English when the site is built: a text missing or added, or one whose placeholders
  (`{email}`) or inline tags (`<kbd>`, `<code>`) differ, fails the build. The window speaks every language of the
  site (`app/README.md`, "Desktop window"), and a page names its buttons as the window does in that language
  (`app/.../ui/i18n/`); the screenshots, and the alt texts that describe them, show the English window. A new
  language: its file, a line in `languages.ts`, an import in `index.ts`, and in the window a file of
  `app/.../ui/i18n/` and an entry of `InterfaceLanguage`.
- `src/styles/site.css`: the layout; colours only through the tokens of `branding/colors.css`. The brand's font has
  no Chinese, Japanese or Korean letters: the visitor's own fonts draw them, by the page's `lang`, and no font is
  fetched for them (`astro.config.mjs` leaves out a subset that claims a few of them without having them).

The root page sends a first visit on to the first language of the browser's list (`navigator.languages`) that
the site has, Traditional Chinese (`zh-Hant`, `zh-TW`, `zh-HK`, `zh-MO`) counting as English, as in the window; a
language chosen in the header's switcher is remembered (`localStorage`) and wins, English too. A
language's own address is never redirected, nor is `/enterprise/`, so a shared link shows what was shared, and a
crawler, which asks for English, stays on the root. `hreflang` links tell search engines which page is which
language; they and the switcher lead to the same page in the other language (`pathOf` in `languages.ts`, the `page`
of `Base.astro`).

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
