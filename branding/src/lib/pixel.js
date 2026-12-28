/*
 * Host's Delight: a tiny pixel-art engine shared by every branding page.
 *
 * Art is drawn on small canvases (1 canvas pixel = 1 art pixel) and scaled up
 * with nearest-neighbour sampling, so every output image stays crisp.
 * Everything is deterministic: random scenery uses a seeded generator, and
 * every animation is a loop of numbered frames (see play()).
 */
(function (global) {
  'use strict';

  // ---------------------------------------------------------------- palette
  const C = {
    ink: '#170a0e',        // outlines

    // Wine: wallpaper, panels, headers, badges.
    w0: '#1d0a11',
    w1: '#2b0f18',
    w2: '#3b1420',
    w3: '#4e1b29',
    w4: '#652534',
    w5: '#81343f',
    w6: '#a24b4c',

    // Night outside the window.
    n0: '#0d1230',
    n1: '#161d48',
    n2: '#232c66',
    n3: '#38438a',
    moon: '#fff3c9',
    moonDim: '#e2cf97',
    star: '#cfd6ff',

    // Table linen.
    white: '#ffffff',
    cream: '#f3e6c8',
    creamLight: '#fffaec',
    creamDim: '#dcc79c',
    creamDark: '#b3966a',
    creamDeep: '#7d6445',
    red: '#c23a3a',
    redLight: '#ec6a5c',
    redDark: '#8a2430',

    // Candlelight.
    flame: '#ff9a35',
    flameHot: '#ffcf57',
    flameCore: '#fff6cf',
    ember: '#d0482a',
    amber: '#f2a53c',
    amberLight: '#ffdc8f',

    brass: '#d9a441',
    brassLight: '#ffe19a',
    brassDark: '#96652a',
    brassDeep: '#5c3a1c',

    // Duskbells.
    dusk: '#8a6fe0',
    duskLight: '#c9baff',
    duskDark: '#553fa6',
    duskDeep: '#34266e',

    wood: '#8a5430',
    woodLight: '#b27a48',
    woodDark: '#5c3420',
    woodDeep: '#3a2016',

    leaf: '#5fa04a',
    leafLight: '#93cf68',
    leafDark: '#3a6e38',

    iron: '#6f6a78',
    ironLight: '#a39db0',
    ironDark: '#45414f',
    ironDeep: '#2b2833',
  };

  // ----------------------------------------------------------------- random
  function rng(seed) {
    let a = seed >>> 0;
    return function () {
      a = (a + 0x6d2b79f5) >>> 0;
      let t = a;
      t = Math.imul(t ^ (t >>> 15), t | 1);
      t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  // ---------------------------------------------------------------- canvas
  function canvas(w, h) {
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    return c;
  }

  function px(ctx, x, y, color) {
    if (!color) return;
    ctx.fillStyle = color;
    ctx.fillRect(x, y, 1, 1);
  }

  function rect(ctx, x, y, w, h, color) {
    ctx.fillStyle = color;
    ctx.fillRect(x, y, w, h);
  }

  /** Nearest-neighbour upscale of an art canvas into a new canvas. */
  function scaled(src, s) {
    const c = canvas(src.width * s, src.height * s);
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(src, 0, 0, c.width, c.height);
    return c;
  }

  /** Shades a hex colour by factor `f` (below 1 darkens, above 1 lightens). */
  function shade(hex, f) {
    return '#' + [0, 2, 4].map((i) => Math.max(0, Math.min(255,
      Math.round(parseInt(hex.slice(1 + i, 3 + i), 16) * f))).toString(16).padStart(2, '0')).join('');
  }

  // ------------------------------------------------------------- dithering
  const BAYER4 = [
    [0, 8, 2, 10],
    [12, 4, 14, 6],
    [3, 11, 1, 9],
    [15, 7, 13, 5],
  ];

  /** Picks between two colours using an ordered dither (t in 0..1). */
  function dither(x, y, t, a, b) {
    return (BAYER4[y & 3][x & 3] + 0.5) / 16 < t ? b : a;
  }

  /** Vertical gradient through `stops` (array of colours) with ordered dithering. */
  function vGradient(ctx, x0, y0, w, h, stops) {
    const n = stops.length - 1;
    for (let y = 0; y < h; y++) {
      const f = (y / Math.max(1, h - 1)) * n;
      const i = Math.min(n - 1, Math.floor(f));
      const t = f - i;
      for (let x = 0; x < w; x++) {
        px(ctx, x0 + x, y0 + y, dither(x0 + x, y0 + y, t, stops[i], stops[i + 1]));
      }
    }
  }

  /** Soft circular glow made of dithered rings, drawn only where `mask` allows. */
  function glow(ctx, cx, cy, radius, colors, mask, squash = 1) {
    const n = colors.length;
    for (let y = Math.floor(cy - radius); y <= cy + radius; y++) {
      for (let x = Math.floor(cx - radius); x <= cx + radius; x++) {
        if (mask && !mask(x, y)) continue;
        const d = Math.hypot(x + 0.5 - cx, (y + 0.5 - cy) / squash) / radius;
        if (d >= 1) continue;
        const f = (1 - d) * n; // 0 at the rim, n at the centre
        const i = Math.floor(f);
        const t = f - i;
        if (i === 0) {
          if ((BAYER4[y & 3][x & 3] + 0.5) / 16 < t) px(ctx, x, y, colors[0]);
        } else {
          px(ctx, x, y, dither(x, y, t, colors[i - 1], colors[Math.min(i, n - 1)]));
        }
      }
    }
  }

  // ---------------------------------------------------------------- sprites
  /**
   * A sprite from an ASCII map. `.` and space are transparent; every other
   * character is looked up in `pal`.
   */
  function sprite(rows, pal) {
    const w = rows[0].length;
    rows.forEach((r, i) => {
      if (r.length !== w) throw new Error(`sprite row ${i} is ${r.length} wide, expected ${w}`);
      [...r].forEach((ch) => {
        if (ch !== '.' && ch !== ' ' && !(ch in pal)) throw new Error(`no colour for '${ch}'`);
      });
    });
    const data = rows.map((r) => [...r].map((ch) => (ch === '.' || ch === ' ' ? null : pal[ch])));
    return { w, h: rows.length, data };
  }

  /**
   * A shaded sprite from an inside-test: pixels touching the outside on the top
   * or left get the light shade, on the bottom or right the dark shade, and a
   * one-pixel outline is added around the shape (so the sprite grows by 2).
   */
  function bevel(w, h, inside, col) {
    const ins = (x, y) => x >= 0 && y >= 0 && x < w && y < h && inside(x, y);
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        let c = null;
        if (ins(x, y)) {
          if (!ins(x, y - 1) || !ins(x - 1, y)) c = col.light || col.fill;
          else if (!ins(x, y + 1) || !ins(x + 1, y)) c = col.dark || col.fill;
          else c = col.fill;
          if (col.paint) c = col.paint(x, y, c) || c;
        } else if (col.outline && (ins(x - 1, y) || ins(x + 1, y) || ins(x, y - 1) || ins(x, y + 1))) {
          c = col.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }

  /** Shaded sprite from a mask drawn with `#` (inside) and `.` (outside). */
  function mask(rows, col) {
    const w = rows[0].length;
    return bevel(w, rows.length, (x, y) => rows[y][x] === '#', col);
  }

  function draw(ctx, spr, x, y, opts = {}) {
    for (let j = 0; j < spr.h; j++) {
      for (let i = 0; i < spr.w; i++) {
        const c = spr.data[j][opts.flip ? spr.w - 1 - i : i];
        if (c) px(ctx, x + i, y + j, opts.tint || c);
      }
    }
  }

  /** Stacks sprites into one: each part is [sprite, x, y]; later parts sit on top. */
  function compose(w, h, parts) {
    const data = Array.from({ length: h }, () => Array(w).fill(null));
    parts.forEach(([spr, ox, oy]) => spr.data.forEach((row, j) => row.forEach((c, i) => {
      const X = ox + i, Y = oy + j;
      if (c && X >= 0 && Y >= 0 && X < w && Y < h) data[Y][X] = c;
    })));
    return { w, h, data };
  }

  /** Adds a one-pixel outline around every opaque pixel (the sprite grows by 2). */
  function outline(spr, color = C.ink) {
    const at = (x, y) => (x >= 0 && y >= 0 && x < spr.w && y < spr.h ? spr.data[y][x] : null);
    const data = [];
    for (let y = -1; y <= spr.h; y++) {
      const row = [];
      for (let x = -1; x <= spr.w; x++) {
        const c = at(x, y);
        row.push(c || (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1) ? color : null));
      }
      data.push(row);
    }
    return { w: spr.w + 2, h: spr.h + 2, data };
  }

  /** Draws a sprite onto its own canvas, scaled by `s`. */
  function spriteCanvas(spr, s) {
    const c = canvas(spr.w, spr.h);
    draw(c.getContext('2d'), spr, 0, 0);
    return scaled(c, s);
  }

  // ------------------------------------------------------------- textures
  /** The mod's own textures, relative to the pages in branding/src. */
  const TEX = '../../common/src/main/resources/assets/hostsdelight/textures/';

  /**
   * Loads one of the mod's textures (e.g. 'item/sticky_bun') as a sprite.
   * Needs Chromium started with --allow-file-access-from-files (render.js does).
   */
  function texture(name) {
    return new Promise((resolve, reject) => {
      const img = new Image();
      img.onload = () => {
        const c = canvas(img.width, img.height);
        const ctx = c.getContext('2d');
        ctx.drawImage(img, 0, 0);
        const d = ctx.getImageData(0, 0, img.width, img.height).data;
        const data = [];
        for (let y = 0; y < img.height; y++) {
          const row = [];
          for (let x = 0; x < img.width; x++) {
            const i = (y * img.width + x) * 4;
            row.push(d[i + 3] < 128 ? null : '#' + [d[i], d[i + 1], d[i + 2]].map((v) => v.toString(16).padStart(2, '0')).join(''));
          }
          data.push(row);
        }
        resolve({ w: img.width, h: img.height, data });
      };
      img.onerror = () => reject(new Error('missing texture ' + name));
      img.src = TEX + name + '.png';
    });
  }

  /** Loads several textures at once: resolves to { name: sprite }. */
  function textures(names) {
    return Promise.all(names.map(texture)).then((list) => Object.fromEntries(names.map((n, i) => [n, list[i]])));
  }

  /**
   * A sprite from an ASCII map of materials: each character names a material
   * ({ fill, light, dark }). Pixels on the top or left edge of the shape get the
   * light shade, on the bottom or right edge the dark shade, and the shape gets
   * a one-pixel outline (so the sprite grows by 2). `flat` lists characters that
   * keep their fill colour wherever they are (for hand-placed details).
   */
  function shaded(rows, mats, opts = {}) {
    const h = rows.length, w = rows[0].length;
    rows.forEach((r, i) => { if (r.length !== w) throw new Error(`row ${i} is ${r.length} wide, expected ${w}`); });
    const at = (x, y) => (x >= 0 && y >= 0 && x < w && y < h && rows[y][x] !== '.' ? rows[y][x] : null);
    const flat = opts.flat || '';
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        const ch = at(x, y);
        let c = null;
        if (ch) {
          const m = mats[ch];
          if (!m) throw new Error(`no material for '${ch}'`);
          if (flat.includes(ch)) c = m.fill;
          else if (!at(x, y - 1) || !at(x - 1, y)) c = m.light || m.fill;
          else if (!at(x, y + 1) || !at(x + 1, y)) c = m.dark || m.fill;
          else c = m.fill;
        } else if (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1)) {
          c = opts.outline === undefined ? C.ink : opts.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }

  /** Blocky heightmap: steps of random width, flat across `flats` ([x0, x1, y]). */
  function heights(w, seed, base, spread, step, flats = []) {
    const rand = rng(seed), h = [];
    let cur = base, run = 0;
    for (let x = 0; x < w; x++) {
      const flat = flats.find(([a, b]) => x >= a && x <= b);
      if (flat) { cur = flat[2]; run = 0; } else if (run-- <= 0) {
        cur = Math.max(base - spread, Math.min(base + spread, cur + Math.round((rand() - 0.5) * 2 * step)));
        run = 2 + Math.floor(rand() * 6);
      }
      h.push(cur);
    }
    return h;
  }

  /** Rounded-rectangle frame: clears the corners and draws a 1px outline. */
  function frame(ctx, w, h, r, outlineColor, inner) {
    const inside = (x, y) => {
      if (x < 0 || y < 0 || x >= w || y >= h) return false;
      const cx = x < r ? r : x >= w - r ? w - r : x + 0.5;
      const cy = y < r ? r : y >= h - r ? h - r : y + 0.5;
      return Math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= r;
    };
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        if (!inside(x, y)) ctx.clearRect(x, y, 1, 1);
        else if (!inside(x - 1, y) || !inside(x + 1, y) || !inside(x, y - 1) || !inside(x, y + 1)) px(ctx, x, y, outlineColor);
        else if (inner && (!inside(x, y - 2) || !inside(x - 2, y) || !inside(x + 2, y))) px(ctx, x, y, inner);
      }
    }
    return inside;
  }

  // ----------------------------------------------------------------- light
  /**
   * Picks a colour from `ramp` (dark to light) for a light level: whole numbers
   * are ramp steps, fractions are dithered between two steps.
   */
  function lit(x, y, level, ramp) {
    const l = Math.max(0, Math.min(ramp.length - 1.001, level));
    const i = Math.floor(l);
    return dither(x, y, l - i, ramp[i], ramp[i + 1]);
  }

  /** Light that falls on (x, y) from lamps of [x, y, radius, strength]. */
  function lamps(x, y, list, squash = 1) {
    let sum = 0;
    for (const [lx, ly, r, s] of list) sum += Math.max(0, 1 - Math.hypot(x + 0.5 - lx, (y + 0.5 - ly) / squash) / r) * s;
    return sum;
  }

  /** Wallpaper, from the darkest corner to right beside a flame. */
  const WALL = [C.w0, C.w1, C.w2, C.w3, C.w4, '#833440', '#a84d41', '#cd7446'];
  /** Linen in the same light. */
  const LINEN = ['#6d4a4a', '#97716a', '#c0a084', C.creamDim, C.cream, C.creamLight];
  const TRIM = ['#5a1822', C.redDark, '#a52f35', C.red, C.redLight];

  const DAMASK = [
    '.....#.....',
    '....###....',
    '...#.#.#...',
    '..##.#.##..',
    '.#..###..#.',
    '.##.###.##.',
    '..#######..',
    '...#.#.#...',
    '..#..#..#..',
    '....###....',
    '.....#.....',
  ];
  /** Whether the damask print on the wallpaper covers (x, y): rows of motifs, every other column half a step down. */
  function damask(x, y) {
    const PX_ = 16, PY = 18;
    const col = Math.floor(x / PX_);
    const u = x - col * PX_, v = (((y + (col & 1 ? PY / 2 : 0)) % PY) + PY) % PY;
    return v < DAMASK.length && u < 11 && DAMASK[v][u] === '#';
  }

  // -------------------------------------------------------- sprite library
  const S = {};

  /** Builds a sprite by painting on it: `paint(p)` gets { set, box, rect, map } to draw with. */
  function build(w, h, paint, outlined = true) {
    const data = Array.from({ length: h }, () => Array(w).fill(null));
    const set = (x, y, c) => { if (x >= 0 && y >= 0 && x < w && y < h) data[y][x] = c; };
    const fill = (x, y, bw, bh, c) => { for (let j = 0; j < bh; j++) for (let i = 0; i < bw; i++) set(x + i, y + j, c); };
    /** A lit block: light along the top and left, dark along the bottom and right. */
    const box = (x, y, bw, bh, m) => {
      for (let j = 0; j < bh; j++) for (let i = 0; i < bw; i++) {
        const c = j === 0 || i === 0 ? m.light : (j === bh - 1 || i === bw - 1 ? m.dark : m.fill);
        set(x + i, y + j, m.spots && c === m.fill && (i * 7 + j * 11 + i * j) % m.every === 0 ? m.spots : c);
      }
    };
    const map = (x, y, rows, pal) => rows.forEach((r, j) => [...r].forEach((ch, i) => { if (ch !== '.' && ch !== ' ') set(x + i, y + j, pal[ch]); }));
    paint({ set, rect: fill, box, map });
    const spr = { w, h, data };
    return outlined ? outline(spr) : spr;
  }

  const M = {
    zombie: { fill: '#5b9650', light: '#7fbb69', dark: '#3d6d3e', spots: '#528a49', every: 5 },
    shirt: { fill: '#2b8f97', light: '#4cb6b9', dark: '#1d636e' },
    bone: { fill: '#d6d2c6', light: '#f6f4ec', dark: '#9b968a', spots: '#c9c4b6', every: 6 },
    creeper: { fill: '#5cb84b', light: '#93e078', dark: '#38822f', spots: '#4aa03c', every: 4 },
    ender: { fill: '#1b1824', light: '#3a3448', dark: '#100e17' },
    spider: { fill: '#3f3331', light: '#64524c', dark: '#271e1d', spots: '#4a3d3a', every: 5 },
    skin: { fill: '#c39f80', light: '#e0c0a0', dark: '#93725a' },
    hat: { fill: '#43305c', light: '#654a86', dark: '#2a1d3d' },
    robe: { fill: '#573d72', light: '#7a5a99', dark: '#382650' },
    phantom: { fill: '#4e5fa6', light: '#7e92d6', dark: '#313c72' },
    warden: { fill: '#1f4550', light: '#386c78', dark: '#122b34', spots: '#1a3b45', every: 5 },
    cream: { fill: C.cream, light: C.creamLight, dark: C.creamDark },
    brass: { fill: C.brass, light: C.brassLight, dark: C.brassDark },
    wood: { fill: C.wood, light: C.woodLight, dark: C.woodDark },
    iron: { fill: C.iron, light: C.ironLight, dark: C.ironDark },
  };

  /** A napkin tucked in under the chin: cream with a red hem. */
  const BIB = [
    'llllllll',
    'lccccccd',
    'lccccccd',
    '.rrrrrr.',
    '..cccd..',
    '...rr...',
  ];
  const BIB_PAL = { l: C.creamLight, c: C.cream, d: C.creamDim, r: C.red };

  /*
   * The guests, as busts: what you see of them above the edge of the table.
   * Options: `blink` closes the eyes, `open` opens the mouth. Every bust is
   * drawn from its own centre line, so faces line up between frames.
   */
  S.zombie = ({ blink, open } = {}) => build(18, 25, (p) => {
    p.box(1, 13, 16, 12, M.shirt);
    p.rect(6, 13, 6, 2, M.zombie.dark);
    p.box(3, 0, 12, 13, M.zombie);
    p.rect(4, 1, 10, 1, '#4b8443');
    if (blink) { p.rect(5, 6, 3, 1, '#335c35'); p.rect(10, 6, 3, 1, '#335c35'); } else {
      p.rect(5, 5, 3, 2, '#142018'); p.rect(10, 5, 3, 2, '#142018');
    }
    p.rect(8, 7, 2, 2, '#3d6d3e');
    if (open) { p.rect(6, 9, 6, 3, '#1f3421'); p.rect(7, 9, 4, 1, '#e8e2c8'); } else p.rect(6, 10, 6, 1, '#2d5130');
    p.map(5, 13, BIB, BIB_PAL);
  });

  S.skeleton = ({ blink, open } = {}) => build(18, 25, (p) => {
    p.rect(8, 13, 2, 12, M.bone.dark);
    [15, 18, 21, 24].forEach((y) => { p.rect(3, y, 12, 1, M.bone.fill); p.rect(3, y, 6, 1, M.bone.light); });
    p.rect(2, 13, 14, 1, M.bone.light);
    p.box(3, 0, 12, 10 + 2, M.bone);
    if (blink) { p.rect(5, 6, 3, 1, '#6b675f'); p.rect(10, 6, 3, 1, '#6b675f'); } else {
      p.rect(5, 4, 3, 3, '#2a272b'); p.rect(10, 4, 3, 3, '#2a272b');
    }
    p.rect(8, 7, 2, 1, '#6b675f');
    if (open) { p.rect(5, 9, 8, 2, '#2a272b'); [5, 7, 9, 11].forEach((x) => p.set(x, 9, M.bone.light)); } else {
      p.rect(5, 9, 8, 1, '#6b675f'); [6, 8, 10, 12].forEach((x) => p.set(x, 9, M.bone.fill));
    }
    p.map(5, 13, BIB, BIB_PAL);
  });

  const CREEPER_FACE = [
    '.kkk..kkk.',
    '.kkk..kkk.',
    '....kk....',
    '...kkkk...',
    '...kkkk...',
    '...k..k...',
  ];
  S.creeper = ({ blink, open } = {}) => build(18, 25, (p) => {
    p.box(4, 12, 10, 13, M.creeper);
    p.box(3, 0, 12, 13, M.creeper);
    const face = CREEPER_FACE.map((r, j) => (blink && j === 0 ? r.replace(/k/g, '.') : r));
    p.map(4, 4, face, { k: '#10240f' });
    if (open) { p.rect(7, 8, 4, 4, '#10240f'); p.rect(8, 10, 2, 1, '#7c2f34'); }
    p.map(5, 13, BIB, BIB_PAL);
  });

  S.enderman = ({ blink, open } = {}) => build(18, 36, (p) => {
    p.box(5, 13, 8, 23, M.ender);
    p.rect(2, 15, 2, 21, M.ender.fill); p.rect(14, 15, 2, 21, M.ender.dark); p.rect(2, 14, 14, 1, M.ender.light);
    p.box(3, 0, 12, open ? 9 : 12, M.ender);
    if (open) { p.rect(4, 9, 10, 1, '#2f1340'); p.box(3, 10, 12, 3, M.ender); }
    if (!blink) {
      p.rect(4, 5, 4, 2, '#c763ee'); p.rect(10, 5, 4, 2, '#c763ee');
      p.rect(5, 5, 2, 1, '#ffe3ff'); p.rect(11, 5, 2, 1, '#ffe3ff');
    } else { p.rect(4, 6, 4, 1, '#4b2563'); p.rect(10, 6, 4, 1, '#4b2563'); }
    p.map(5, 14, BIB, BIB_PAL);
  });

  S.spider = ({ blink, open } = {}) => build(28, 19, (p) => {
    const leg = (pts) => pts.forEach(([x, y], i) => { p.rect(x, y, 2, 2, i < 2 ? M.spider.fill : M.spider.dark); p.rect(26 - x, y, 2, 2, M.spider.dark); });
    leg([[7, 9], [5, 7], [3, 5], [1, 4], [0, 6], [0, 8]]);
    leg([[7, 11], [5, 10], [3, 9], [1, 10], [1, 12], [0, 14]]);
    leg([[7, 13], [5, 13], [3, 14], [2, 16], [1, 17]]);
    p.box(9, 1, 10, 5, M.spider);
    p.box(8, 4, 12, 11, M.spider);
    const eye = (x, y, w) => { p.rect(x, y, w, blink ? 1 : w, blink ? '#5b1d20' : '#e23b3b'); if (!blink && w > 1) p.set(x, y, '#ffb0a0'); };
    eye(10, 7, 2); eye(16, 7, 2); eye(9, 5, 1); eye(12, 5, 1); eye(15, 5, 1); eye(18, 5, 1);
    p.rect(11, open ? 12 : 11, 2, 3, '#a89a90'); p.rect(15, open ? 12 : 11, 2, 3, '#a89a90');
    if (open) p.rect(13, 11, 2, 2, '#160d0d');
  });

  S.witch = ({ blink, open } = {}) => build(20, 32, (p) => {
    p.box(2, 20, 16, 12, M.robe);
    p.box(5, 8, 10, 12, M.skin);
    if (blink) { p.rect(6, 12, 2, 1, M.skin.dark); p.rect(12, 12, 2, 1, M.skin.dark); } else {
      p.rect(6, 11, 2, 2, C.white); p.rect(12, 11, 2, 2, C.white); p.rect(7, 11, 1, 2, '#7a3fa0'); p.rect(12, 11, 1, 2, '#7a3fa0');
    }
    p.rect(6, 10, 3, 1, '#4b3526'); p.rect(11, 10, 3, 1, '#4b3526');
    if (open) p.rect(7, 17, 6, 2, '#5a2a2a'); else p.rect(7, 18, 6, 1, '#7a5742');
    p.box(9, 12, 3, 6, { fill: '#b48b6c', light: '#d2ab8a', dark: '#8b684e' }); p.set(10, 16, '#5a7a3c');
    p.box(1, 6, 18, 3, M.hat);
    p.box(4, 2, 11, 4, M.hat); p.box(8, -2, 7, 5, M.hat); p.rect(12, 0, 4, 2, M.hat.dark);
    p.rect(4, 5, 11, 1, '#3f7a3a'); p.rect(8, 4, 3, 3, C.brass); p.set(9, 5, M.hat.dark);
    p.map(6, 20, BIB, BIB_PAL);
  });

  /** A phantom seen head-on, `flap` from -1 (wings down) to 1 (wings up). */
  S.phantom = ({ flap = 0, blink } = {}) => build(34, 19, (p) => {
    for (let i = 0; i < 12; i++) {
      const bend = i < 5 ? 0 : (i - 5) * 0.7;
      const y = Math.round(9 - flap * (i * 0.35 + bend * 0.35)), t = i < 4 ? 4 : i < 9 ? 3 : 2;
      for (let j = 0; j < t; j++) {
        const c = j === 0 ? M.phantom.light : j === t - 1 ? M.phantom.dark : M.phantom.fill;
        p.set(11 - i, y + j, c); p.set(22 + i, y + j, c);
      }
    }
    p.box(12, 7, 10, 7, M.phantom);
    if (!blink) { p.rect(13, 9, 3, 2, '#9dff6a'); p.rect(18, 9, 3, 2, '#9dff6a'); p.set(14, 9, C.white); p.set(19, 9, C.white); } else {
      p.rect(13, 10, 3, 1, M.phantom.dark); p.rect(18, 10, 3, 1, M.phantom.dark);
    }
    p.rect(14, 12, 6, 1, '#1d2447'); p.set(14, 13, '#d9def5'); p.set(19, 13, '#d9def5');
  });

  /** The Warden: horns that light up, a dark maw, and souls glowing in its chest. */
  S.warden = ({ glow: g = 0, open } = {}) => build(26, 26, (p) => {
    const hot = [ '#1c8a8a', '#35c9bf', '#b9fff2' ][g];
    p.box(1, 14, 24, 12, M.warden);
    p.box(5, 3, 16, 13, M.warden);
    [[0, 1], [1, 0], [2, 1], [3, 2], [4, 3], [3, 4], [4, 5], [2, 3], [1, 2], [0, 3]].forEach(([x, y]) => {
      p.set(x, y + 1, x < 2 ? hot : M.warden.light); p.set(25 - x, y + 1, x < 2 ? hot : M.warden.dark);
    });
    p.rect(8, open ? 9 : 10, 10, open ? 5 : 3, '#08161b');
    [8, 10, 13, 15, 17].forEach((x) => p.set(x, open ? 9 : 10, '#a9c4bd')); [9, 12, 16].forEach((x) => p.set(x, open ? 13 : 12, '#a9c4bd'));
    p.rect(8, 18, 10, 6, '#0a1c22');
    [[9, 19], [12, 20], [15, 19], [10, 22], [14, 22]].forEach(([x, y]) => p.rect(x, y, 2, 1, hot));
    [8, 11, 14, 17].forEach((x) => p.rect(x, 18, 1, 6, M.warden.light));
  });

  S.cat = ({ blink } = {}) => build(15, 14, (p) => {
    const m = { fill: '#3a3440', light: '#5a5264', dark: '#25212b' };
    p.rect(2, 0, 2, 3, m.fill); p.rect(11, 0, 2, 3, m.fill); p.set(2, 1, '#c98a8a'); p.set(12, 1, '#c98a8a');
    p.box(1, 2, 13, 9, m);
    if (blink) { p.rect(3, 6, 3, 1, m.dark); p.rect(9, 6, 3, 1, m.dark); } else {
      p.rect(3, 5, 3, 2, '#b6e85a'); p.rect(9, 5, 3, 2, '#b6e85a'); p.rect(4, 5, 1, 2, C.ink); p.rect(10, 5, 1, 2, C.ink);
    }
    p.rect(6, 7, 3, 1, '#d99a9a'); p.rect(5, 8, 5, 2, '#cfc7d6'); p.set(7, 9, m.dark);
    p.box(3, 11, 9, 3, m);
  });

  // A flame: four shapes that follow each other in a loop.
  const FLAMES = [
    ['..a..', '..b..', '.abb.', '.bcb.', 'abccb', 'abccb', '.bcb.'],
    ['.....', '..a..', '.ab..', '.bcba', 'abccb', '.bccb', '.bcb.'],
    ['...a.', '..ab.', '..bb.', '.bcb.', 'abccb', 'abccb', '.bcb.'],
    ['.....', '...a.', '..bba', 'abcb.', '.bccb', 'abccb', '.bcb.'],
  ];
  S.flame = (k = 0) => sprite(FLAMES[((k % 4) + 4) % 4], { a: C.flame, b: C.flameHot, c: C.flameCore });

  /** A brass candelabra with three candles. Its flames go at S.candelabra.flames. */
  S.candelabra = () => shaded([
    '.......CCC.......',
    '.......CCC.......',
    '.CCC...CCC...CCC.',
    '.CCC...CCC...CCC.',
    '.CCC...CCC...CCC.',
    '.CCC..BBBBB..CCC.',
    'BBBBB..BBB..BBBBB',
    '.BBB...BBB...BBB.',
    '..B....BBB....B..',
    '..BB....B....BB..',
    '...BB..BBB..BB...',
    '....BBBBBBBBB....',
    '......BBBBB......',
    '.......BBB.......',
    '........B........',
    '.......BBB.......',
    '.......BBB.......',
    '........B........',
    '.......BBB.......',
    '.....BBBBBBB.....',
    '...BBBBBBBBBBB...',
  ], { C: M.cream, B: M.brass });
  S.candelabra.flames = [[1, -4], [7, -6], [13, -4]];
  /** Draws a candelabra with burning candles; its flames flicker with `k`. */
  function candelabra(ctx, x, y, k, isLit = true) {
    draw(ctx, S.candelabra(), x, y);
    if (isLit) S.candelabra.flames.forEach(([fx, fy], i) => draw(ctx, S.flame(k + i * 3 + (i === 1 ? 1 : 0)), x + fx, y + fy));
  }

  /** One candle in a brass holder. */
  S.candle = (h = 6) => shaded([...Array(h).fill('..CCC..'), 'BBBBBBB', '.BBBBB.'], { C: M.cream, B: M.brass });

  /** The dinner bell, `swing` -1, 0 or 1. */
  S.bell = (swing = 0) => {
    const rows = [
      '.....H.....',
      '....HHH....',
      '....HHH....',
      '.....H.....',
      '....BBB....',
      '...BBBBB...',
      '..BBBBBBB..',
      '..BBBBBBB..',
      '..BBBBBBB..',
      '..BBBBBBB..',
      '.BBBBBBBBB.',
      'BBBBBBBBBBB',
    ];
    const lean = rows.map((r, j) => {
      const by = Math.round(swing * (rows.length - 1 - j) / 4);
      return '.'.repeat(3 + by) + r + '.'.repeat(3 - by);
    });
    const clap = '.'.repeat(7 - swing) + 'KKK' + '.'.repeat(7 + swing);
    return shaded([...lean, clap], { H: M.wood, B: M.brass, K: { fill: C.brassDark } });
  };

  /** A supper table seen from the front, `w` wide: cloth with a red hem over wooden legs. */
  S.table = (w = 24) => build(w, 15, (p) => {
    p.box(2, 8, 3, 7, M.wood); p.box(w - 5, 8, 3, 7, M.wood);
    p.rect(0, 0, w, 3, C.creamLight); p.rect(0, 2, w, 1, C.cream);
    for (let x = 0; x < w; x++) {
      const fold = x % 6;
      const drop = fold === 0 || fold === 5 ? 9 : 10;
      for (let y = 3; y < drop; y++) p.set(x, y, fold === 5 ? C.creamDark : fold === 0 ? C.creamDim : y === 3 ? C.creamDim : C.cream);
      p.set(x, drop - 2, fold === 5 ? C.redDark : C.red);
    }
  });

  /** A dining chair, turned a little so that its cushion shows. */
  S.chair = () => build(14, 20, (p) => {
    p.box(1, 0, 2, 20, M.wood); p.box(11, 0, 2, 20, M.wood);
    p.box(1, 1, 12, 3, M.wood); p.box(3, 6, 8, 2, M.wood);
    p.box(0, 10, 14, 4, { fill: C.red, light: C.redLight, dark: C.redDark });
    p.rect(0, 14, 14, 1, C.woodDark);
  });

  /** A cooking pot. */
  S.pot = () => build(18, 14, (p) => {
    p.rect(0, 4, 2, 3, C.ironDark); p.rect(16, 4, 2, 3, C.ironDark);
    p.box(1, 3, 16, 10, M.iron); p.rect(3, 13, 12, 1, C.ironDeep);
    p.rect(1, 1, 16, 2, C.ironLight); p.rect(2, 1, 14, 2, '#7a3a24'); p.rect(4, 1, 3, 1, '#d9803f'); p.rect(9, 2, 3, 1, '#5fa04a'); p.rect(12, 1, 2, 1, '#f3e6c8');
    p.rect(3, 5, 2, 5, C.ironLight);
  });

  /** Three wisps of steam, for whatever is hot. */
  function steam(ctx, x, y, k, n = 12, mask) {
    [[0, 0], [5, 4], [9, 8]].forEach(([dx, phase]) => {
      const a = ((k + phase) % n) / n;
      for (let j = 0; j < 4; j++) {
        const py = Math.round(y - a * 9 - j), px_ = x + dx + Math.round(Math.sin((py + phase) * 0.9) * 1);
        if (a > 0.75 && j % 2) continue;
        if (!mask || mask(px_, py)) px(ctx, px_, py, a < 0.5 ? C.creamDim : '#8f6a66');
      }
    });
  }

  /** A plate with something on it: `food` is a list of colours for the mound. */
  S.plate = (food = null) => build(11, 6, (p) => {
    p.rect(0, 4, 11, 1, C.creamLight); p.rect(1, 5, 9, 1, C.creamDim);
    if (food) p.map(1, 1, ['...aab...', '.aabbabb.', 'cabbabbcb'], { a: food[0], b: food[1], c: food[2] || food[1] });
  });

  /** A duskbell in bloom, or closed. */
  S.duskbell = (open = true) => sprite(open ? [
    '....oo.....',
    '...oglo....',
    '..oglLvo...',
    '.oglLLvvo..',
    '.ovLLvvdo..',
    'ovLdvvdddo.',
    'ovdYdvdYdo.',
    '.oYyodoyo..',
    '..oo.go....',
    '.....go.oo.',
    '..oo.gooGgo',
    '.oGgoggGgo.',
    '..ogggGgo..',
    '...oogo....',
    '.....go....',
  ] : [
    '...........',
    '....oo.....',
    '...ovvo....',
    '..ovlvdo...',
    '..ovvddo...',
    '..ovvddo...',
    '...ovdo....',
    '...ogdo....',
    '....ogo....',
    '.....go.oo.',
    '..oo.gooGgo',
    '.oGgoggGgo.',
    '..ogggGgo..',
    '...oogo....',
    '.....go....',
  ], { o: C.ink, l: C.duskLight, L: '#a994f2', v: C.dusk, d: C.duskDark, g: C.leaf, G: C.leafLight, Y: C.flameHot, y: C.amber });

  /** A burp, contained for now: a jar with a green fizz in it. */
  S.puff = (size = 3) => mask(size === 1 ? ['.#.', '###', '.#.'] : size === 2 ? ['.##.', '####', '####', '.##.'] : ['.###.', '#####', '#####', '#####', '.###.'],
    { fill: C.leafLight, light: '#d3f5a8', dark: C.leaf, outline: null });

  /** A tied-up present. */
  S.gift = () => build(14, 14, (p) => {
    p.box(1, 5, 12, 9, { fill: C.dusk, light: C.duskLight, dark: C.duskDark });
    p.box(0, 3, 14, 3, { fill: C.dusk, light: C.duskLight, dark: C.duskDark });
    p.rect(6, 3, 2, 11, C.amberLight); p.rect(7, 3, 1, 11, C.amber);
    p.map(3, 0, ['aa....aa', 'a.a..a.a', '.aaaaaa.'], { a: C.amberLight });
  });

  /** The guestbook: red leather, a brass fork on the cover, a bookmark. */
  S.book = () => build(14, 16, (p) => {
    p.box(0, 0, 13, 15, { fill: C.red, light: C.redLight, dark: C.redDark });
    p.rect(0, 0, 2, 15, C.redDark); p.rect(2, 14, 11, 2, C.cream); p.rect(2, 15, 11, 1, C.creamDark);
    p.map(5, 3, ['b.b.b', 'b.b.b', 'bbbbb', '..b..', '..b..', '..b..', '..b..', '..b..'], { b: C.brassLight });
    p.rect(10, 0, 2, 5, C.dusk);
  });

  S.cloche = (lift = 0) => build(20, 16 + 2, (p) => {
    const m = { fill: '#c9c4d6', light: '#ffffff', dark: '#8d879c' };
    p.rect(8, 1, 4, 2, C.brass); p.rect(9, 0, 2, 1, C.brassLight);
    [[6, 8], [4, 12], [3, 14], [2, 16], [2, 16], [1, 18], [1, 18], [1, 18]].forEach(([x, w], j) => {
      p.rect(x, 3 + j, w, 1, m.fill); p.rect(x, 3 + j, 2, 1, m.light); p.rect(x + w - 3, 3 + j, 3, 1, m.dark);
    });
    p.rect(5, 5, 2, 4, m.light); p.rect(0, 11, 20, 1, '#eeeaf6'); p.rect(0, 13, 20, 2, C.brass); p.rect(0, 13, 20, 1, C.brassLight); p.rect(3, 15, 14, 1, C.brassDark);
    p.rect(0, 12, 20, 1, m.dark);
  });

  S.fork = () => build(5, 16, (p) => p.map(0, 0, ['l.l.l', 'l.l.l', 'l.l.l', 'l.l.l', 'lllll', '.lfd.', '..f..', '..f..', '..f..', '..f..', '..f..', '.lfd.', '.lfd.', '.lfd.', '.lfd.', '..f..'], { l: '#ffffff', f: '#c9c4d6', d: '#8d879c' }));
  S.knife = () => build(4, 16, (p) => p.map(0, 0, ['.l..', 'llf.', 'llf.', 'llfd', 'llfd', 'llfd', 'llfd', 'llfd', '.lfd', '.bb.', '.fd.', '.fd.', '.fd.', '.fd.', '.fd.', '.fd.'], { l: '#ffffff', f: '#c9c4d6', d: '#8d879c', b: C.brass }));

  // Icons for the section headers.
  S.star = () => mask(['....#....', '....#....', '...###...', '..#####..', '#########', '..#####..', '...###...', '....#....', '....#....'],
    { fill: C.amber, light: C.amberLight, dark: C.brassDark, outline: C.ink });
  S.sparkle = (color = C.amberLight, core = C.white, rim = C.amber) => sprite(['..a..', '..b..', 'abcba', '..b..', '..a..'], { a: rim, b: color, c: core });
  S.moon = (n = 13) => {
    const r = n / 2;
    return bevel(n, n, (x, y) => Math.hypot(x + 0.5 - r, y + 0.5 - r) <= r && Math.hypot(x + 0.5 - r - n * 0.32, y + 0.5 - r + n * 0.12) > r * 0.82,
      { fill: '#f6e2a6', light: C.moon, dark: '#cfae66', outline: C.ink });
  };
  S.arrow = () => mask(['..#####..', '..#####..', '..#####..', '#########', '.#######.', '..#####..', '...###...', '....#....'],
    { fill: C.amber, light: C.amberLight, dark: C.brassDark, outline: C.ink });
  S.tray = () => mask(['#.........#', '#.........#', '###########'], { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });
  /** A small right-pointing arrow for diagrams. */
  S.next = () => mask(['....#...', '....##..', '#######.', '########', '#######.', '....##..', '....#...'], { fill: C.amber, light: C.amberLight, dark: C.brassDark, outline: C.ink });
  S.question = () => mask(['.#####.', '###.###', '##...##', '....###', '...###.', '..###..', '..##...', '.......', '..##...', '..##...'],
    { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });
  S.gear = (d = 15) => {
    const c = d / 2;
    return bevel(d, d, (x, y) => {
      const dx = x + 0.5 - c, dy = y + 0.5 - c, r = Math.hypot(dx, dy), a = Math.atan2(dy, dx) + Math.PI / 8;
      return r >= d * 0.16 && (r <= d * 0.36 || (r <= d * 0.5 && ((a / (Math.PI / 4)) % 1 + 1) % 1 < 0.5));
    }, { fill: C.brass, light: C.brassLight, dark: C.brassDark, outline: C.ink });
  };
  S.puzzle = () => mask([
    '....####........', '...######.......', '...######.......', '....####........', '############....', '############....', '############....', '############.##.',
    '..##############', '..##############', '..##############', '..##############', '############.##.', '############....', '############....', '############....',
  ], { fill: C.dusk, light: C.duskLight, dark: C.duskDark, outline: C.ink });
  S.bubble = () => {
    const dots = [[4, 4], [5, 4], [7, 4], [8, 4], [10, 4], [11, 4], [4, 5], [5, 5], [7, 5], [8, 5], [10, 5], [11, 5]];
    return bevel(15, 12, (x, y) => {
      const X = x + 0.5, Y = y + 0.5;
      return ((X >= 1 && X <= 14 && Y <= 9) && !((X < 2 && Y < 1) || (X > 13 && Y < 1) || (X < 2 && Y > 8) || (X > 13 && Y > 8))) || (Y > 9 && X >= 3 && X <= 3.5 + (12 - Y) * 1.4);
    }, { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink, paint: (x, y) => (dots.some(([a, b]) => a === x && b === y) ? C.w3 : null) });
  };
  S.hammer = () => {
    const head = mask(['.##########.', '############', '############', '.##########.'], { fill: C.iron, light: C.ironLight, dark: C.ironDark, outline: C.ink });
    const handle = mask(Array(8).fill('##'), { fill: C.wood, light: C.woodLight, dark: C.woodDark, outline: C.ink });
    return compose(head.w, head.h + handle.h - 1, [[handle, 5, head.h - 1], [head, 0, 0]]);
  };

  // ----------------------------------------------------------------- scenes
  /**
   * The table that runs through the banner, headers and footer: a strip of
   * linen from x0 to x1, its top edge at `y`, `depth` pixels of table top and
   * `drop` pixels of cloth hanging down. `level(x, y)` lights it.
   */
  function cloth(ctx, x0, x1, y, depth, drop, level, visible = () => true) {
    for (let x = x0; x <= x1; x++) {
      const fold = ((x % 9) + 9) % 9;
      const len = drop - (fold === 0 || fold === 8 ? 1 : 0);
      for (let j = 0; j < depth + len; j++) {
        if (!visible(x, y + j)) continue;
        const l = level(x, y + j);
        let c;
        if (j === 0) c = lit(x, y, l + 1.2, LINEN);
        else if (j < depth) c = lit(x, y + j, l + 0.6, LINEN);
        else if (j === depth) c = lit(x, y + j, l - 1.1, LINEN);
        else if (j === depth + len - 2) c = lit(x, y + j, l - (fold > 6 ? 1.2 : 0), TRIM);
        else c = lit(x, y + j, l - (fold > 6 ? 1.6 : fold === 0 ? 0.8 : 0), LINEN);
        px(ctx, x, y + j, c);
      }
      if (visible(x, y + depth + len)) px(ctx, x, y + depth + len, C.ink);
    }
  }

  /** The 32×32 mod icon: a creeper at the table, napkin on, cutlery ready. `k` flickers the candlelight. */
  function icon(k = 0) {
    const W = 32, H = 32;
    const sub = canvas(W, H), c = sub.getContext('2d');
    const mask_ = canvas(W, H), mc = mask_.getContext('2d', { willReadFrequently: true });
    rect(mc, 0, 0, W, H, C.ink);
    const inside = frame(mc, W, H, 3, C.ink, null);
    const inner = (x, y) => inside(x, y) && x > 0 && y > 0 && x < W - 1 && y < H - 1;
    const wobble = [0, 0.8, 0.3, -0.5, 0.5, -0.2, 0.9, -0.6][k % 8];
    const lights = [[16, 11, 25 + wobble, 5.6]];
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      if (inner(x, y)) px(c, x, y, lit(x, y, 0.8 + lamps(x, y, lights), WALL));
    }
    const blink = k === 5;
    draw(c, S.creeper({ blink }), 6, 3);
    cloth(c, 1, 30, 25, 3, 7, () => 3.6, inner);
    draw(c, S.fork(), 1, 11);
    draw(c, S.knife(), 25, 11);
    // A plate in front of the guest.
    draw(c, build(14, 4, (p) => { p.rect(1, 0, 12, 1, C.white); p.rect(0, 1, 14, 2, C.creamLight); p.rect(3, 1, 8, 1, C.creamDim); p.rect(1, 3, 12, 1, C.creamDark); }), 8, 23);
    draw(c, build(8, 4, (p) => p.map(0, 0, ['..aab...', '.abbcab.', 'abcbbabb', 'cbbabbcb'], { a: '#ffb04a', b: '#d9612c', c: '#8f2f22' })), 11, 19);
    frame(c, W, H, 3, C.ink, null);
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      if (!inner(x, y)) continue;
      const tl = !inner(x - 1, y) || !inner(x, y - 1), br = !inner(x + 1, y) || !inner(x, y + 1);
      if (tl && !br) px(c, x, y, C.brass);
      else if (br && !tl) px(c, x, y, C.brassDark);
    }
    return sub;
  }

  // -------------------------------------------------------------- animation
  /** An art canvas of w×h that is shown `s` times larger at the back of #art. */
  function stage(w, h, s) {
    const art = canvas(w, h), view = canvas(w * s, h * s);
    document.getElementById('art').prepend(view);
    return { ctx: art.getContext('2d', { willReadFrequently: true }), show() {
      const v = view.getContext('2d');
      v.imageSmoothingEnabled = false;
      v.clearRect(0, 0, view.width, view.height);
      v.drawImage(art, 0, 0, view.width, view.height);
    } };
  }

  /**
   * Runs a page as a loop of `frames` frames, `delay` ms each. `paint(k)` draws
   * frame k. render.js asks for the frames one by one; in a normal browser tab
   * the page simply plays.
   */
  function play(frames, delay, paint) {
    global.LOOP = { frames, delay };
    global.show = (k) => paint(k % frames);
    document.fonts.ready.then(() => {
      paint(0);
      requestAnimationFrame(() => { document.body.dataset.ready = '1'; });
      if (!navigator.webdriver) { let k = 0; setInterval(() => paint(++k % frames), delay); }
    }).catch((e) => console.error(e.message));
  }

  /** Marks a page without animation as finished (render.js waits for this). */
  function ready() { play(1, 1000, () => {}); }

  function param(name, fallback) {
    const v = new URLSearchParams(location.search).get(name);
    return v === null ? fallback : v;
  }

  global.PX = {
    C, M, rng, canvas, px, rect, scaled, shade, dither, vGradient, glow, sprite, bevel, mask, draw, compose, outline, shaded, build,
    spriteCanvas, texture, textures, S, lit, lamps, WALL, LINEN, TRIM, damask, cloth, candelabra, steam, heights, frame, icon, stage, play, ready, param,
  };
})(window);
