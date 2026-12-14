# LingoSmash

**Smash language barriers.** Desktop translation, without the friction: LingoSmash translates on your computer,
with a translation model that runs locally through llama.cpp. A window with a tray icon and Ctrl+C+C, and a
command line, for Linux and Windows.

| Folder | What |
|---|---|
| [`app/`](app/README.md) | The app: `lingosmash` on the command line and `lingosmash-ui`, the window. Kotlin on llama.cpp's C API through Java's FFM, GraalVM native images, distributions for Linux x86_64 and Windows x64 |
| [`site/`](site/README.md) | The website, an Astro project published on GitHub Pages |
| [`branding/`](branding/README.md) | The brand kit: logo, symbol, app icon, colours, the guide; the app and the website take their artwork from here |
| `server/`, `proto/` | Not yet: a server, and the protobuf contract it shares with the app |

Each part builds on its own, when its files change: `.github/workflows/app.yml` for `app/` (and `branding/`,
whose icons the window takes), `pages.yml` for `site/` and `branding/`. `pr-agent.yml` reviews pull requests.
`.claude/skills/` are the review and working rules for Claude Code.

## Releases

Each part is released on its own, with tags of its own: `app/v1.2.0`, later `server/v1.0.0`. An app release
is made by **Actions > release app > Run workflow** with the version, or by pushing such a tag; see
[`app/README.md`](app/README.md#releases). Downloads: [GitHub releases](https://github.com/hlavki/lingosmash/releases).

## Support

LingoSmash is free. If it saves you time, you can [buy me a coffee](https://buymeacoffee.com/hlavki).
