<img src="logo.gif" alt="Host's Delight" width="420">

# Branding

The logo, banner, diagrams, section headers and badges for Host's Delight. They are all drawn in code, from the HTML pages in [`src/`](src), and rendered with Chromium, so they stay crisp and can be rendered again when something changes. Most of them move: a page draws each frame of its loop, and `render.js` puts the frames into a GIF.

## Assets

| File | Size | Used for |
| --- | --- | --- |
| [`icon.png`](icon.png), [`icon.gif`](icon.gif) | 512 × 512 | Project avatar on CurseForge, still or with flickering candlelight |
| [`logo.png`](logo.png), [`logo.gif`](logo.gif) | 1040 × 464 | The name with a few guests, on a transparent background |
| [`banner.gif`](banner.gif) | 1600 × 512 | Animated banner at the top of the README and the CurseForge page |
| [`banner.png`](banner.png) | 1600 × 512 | The same banner, standing still |
| [`first-dinner.gif`](first-dinner.gif) | 1600 × 432 | The five steps of a dinner |
| [`guests.gif`](guests.gif) | 1600 × 992 | Who comes, what they like and what they leave |
| [`footer.gif`](footer.gif) | 1600 × 256 | Closing banner |
| [`headers/`](headers) | 1600 × 160 | Section headers |
| [`badges/`](badges) | 80 px high | Loader, LTS, dependency and download badges. Show them at `height="40"` |
| [`items/`](items) | 64 × 64 | Item icons for tables. Show them at `width="32"` |
| [`in-game/`](in-game) | up to 1280 × 640 | Pictures and a clip taken in the game |
| [`../common/src/main/resources/hostsdelight.png`](../common/src/main/resources/hostsdelight.png) | 256 × 256 | The mod icon in the game. The other branches have a copy |

The badges are rendered at twice their display size, so they stay sharp on high-density screens.

## Where they're used

- [`README.md`](../README.md) uses relative paths.
- [`curseforge.html`](../curseforge.html), and the READMEs of the other branches, load the images from `https://raw.githubusercontent.com/ISenseHostility/Hosts-Delight/main/branding/…`, so changes show up there once they are on the `main` branch.

## Rendering

```bash
cd branding
npm install
npx playwright install chromium
npm run render              # everything
npm run render -- headers/  # only outputs whose path contains "headers/"
```

[`render.js`](render.js) lists every output. To add a section header or badge, add a line to its `headers` or `badges` list and render again. Open any page of [`src/`](src) in a browser to see it play.

| Source | What it draws |
| --- | --- |
| [`src/lib/pixel.js`](src/lib/pixel.js) | Palette, sprites (the guests, furniture, food, icons) and helpers for candlelight, damask, tablecloths and animation. The 32 × 32 mod icon is `PX.icon()` |
| [`src/lib/base.css`](src/lib/base.css) | Fonts, the wordmark with its gleam, and chips |
| [`src/banner.html`](src/banner.html) | The banner (200 × 64 pixel scene at 8×, 24 frames) |
| [`src/header.html`](src/header.html) | Section headers, `?title=…&icon=…` |
| [`src/badge.html`](src/badge.html) | Badges, `?kind=platform\|loader\|lts\|requires` |
| [`src/item.html`](src/item.html) | Item icons, `?texture=item/…` or `?sprite=…` |
| [`src/first-dinner.html`](src/first-dinner.html), [`src/guests.html`](src/guests.html) | The diagrams |
| [`src/icon.html`](src/icon.html), [`src/logo.html`](src/logo.html), [`src/footer.html`](src/footer.html) | The rest |
| [`src/sprites.html`](src/sprites.html) | Every sprite on one sheet, for `npm run render -- sprites` |

## Palette

| Colour | Hex | Used for |
| --- | --- | --- |
| Ink | `#170a0e` | Outlines |
| Wine | `#2b0f18` `#4e1b29` `#81343f` | Wallpaper, panels, badges |
| Linen | `#f3e6c8` `#fffaec` | Tablecloths, napkins, text |
| Hem | `#c23a3a` | The red edge of the linen |
| Candlelight | `#f2a53c` `#ffdc8f` | Wordmark, flames |
| Brass | `#d9a441` | Candelabra, frames |
| Duskbell | `#8a6fe0` `#c9baff` | Flowers, gifts, LTS badges |
| Night | `#0d1230` `#232c66` | The window |

## Credits

- Fonts: Jersey 10, Silkscreen and Pixelify Sans, under the SIL Open Font License ([`src/fonts/OFL.txt`](src/fonts/OFL.txt)).
- CurseForge and GitHub glyphs: [Simple Icons](https://simpleicons.org) (CC0).
- Everything else is drawn for this mod, under its [MIT License](../LICENSE). No Minecraft or Farmer's Delight textures are used, apart from what is visible in the pictures in `in-game/`.
