# LingoSmash branding

Brand kit v1.0, concept 02: the folded L, two colours, one gesture. `brand-guide.pdf` is the whole guide;
this page is the short version and says where each file is used.

| File | What | Used by |
|---|---|---|
| `logo.svg` | Horizontal lockup: symbol and the outlined "LingoSmash" wordmark in ink | the website's header, inlined so that the wordmark takes white on dark (`site/src/layouts/Base.astro`) |
| `logo-reverse.svg` | The reverse lockup: `logo.svg` with the wordmark white, for dark backgrounds (made from it: change `logo.svg`, then this) | the repository's README in dark mode |
| `symbol.svg` | The folded L alone, transparent | the website's favicon and hero; the window's header and waiting screens; the tray, in one colour (made from it by `Brand.kt`) |
| `app-icon.svg` | The symbol on a white rounded tile, 512 px | the window's icon (task bar, window list) |
| `colors.css` | The colour tokens as CSS custom properties, light and `[data-theme="dark"]` | the website |
| `brand-guide.pdf` | The guide: logo use, colour system, typography, voice | people |

## Rules, in brief

- **Name**: LingoSmash in text and the window; the commands stay `lingosmash` and `lingosmash-ui`.
- **Tagline**: "Smash language barriers." Descriptor: "Desktop translation, without the friction."
- **Voice**: brief, plain-spoken, active. No AI buzzwords, no unverified claims about privacy, speed,
  supported languages or providers.
- **Logo**: the full lockup for web and documents (at least 160 px wide), the symbol alone for launchers,
  compact headers and favicons (at least 16 px). Clear space: 12.5 % of the symbol's height. Keep slant, fold,
  proportions and gradient directions; no shadows, outlines, stretching or rotation.
- **Colour**: blue leads interaction and navigation, orange is a focused accent, backgrounds stay quiet; the
  gradients are for the brand artwork. Button text uses the `on-primary` and `on-accent` tokens.
- **Type**: Google Sans Flex (SIL Open Font License) with rounded terminals, its `ROND` axis at 100, for
  interface and text, system sans-serif as the fallback; large headings in weight 500, set tight. The rounded
  terminals echo the soft corners of the symbol. It replaces the guide's Inter, which the PDF still names. The
  website serves it (Fontsource); the window still draws with its toolkit's default. The wordmark is
  outlined, so the logos need no font.

## Still missing

The guide's handoff lists assets that are not here yet: PNG sizes 16 to 1024 px, ICO (Windows), ICNS
(macOS), the reverse and single-colour lockups, the dark desktop icon, and a monochrome symbolic tray icon
for Linux. The window draws its icons from the SVGs here, the tray's one-colour symbol included; what still
needs files is jpackage's `--icon` (PNG on Linux, ICO on Windows), which gives the launcher file itself
(`lingosmash-ui.exe`) its icon.
