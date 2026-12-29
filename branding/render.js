#!/usr/bin/env node
/*
 * Renders every branding image from the HTML sources in ./src.
 *
 *   node render.js            render everything
 *   node render.js headers/   render only outputs whose path contains "headers/"
 *   node render.js sprites    render a preview sheet of every sprite to build/
 *
 * A .gif output is the page's whole loop, a .png output its first frame.
 * Needs Playwright with Chromium: npm install && npx playwright install chromium
 */
const path = require('path');
const fs = require('fs');
const { chromium } = require('playwright');

const ROOT = __dirname;
const REPO = path.resolve(ROOT, '..');
const TABS = 4; // pages rendered side by side

const headers = [
  ['about', 'About', 'cloche'],
  ['features', 'Features', 'star'],
  ['first-dinner', 'Your first dinner', 'bell'],
  ['guests', 'The guests', 'creeper'],
  ['truce', 'The truce', 'candle'],
  ['regulars', 'Regulars and the Guestbook', 'book'],
  ['warden', 'Dinner with the Warden', 'warden'],
  ['duskbells', 'Duskbells', 'duskbell'],
  ['recipes', 'Recipes', 'pot'],
  ['gallery', 'Gallery', 'moon'],
  ['installation', 'Installation', 'arrow'],
  ['supported-versions', 'Supported versions', 'shield'],
  ['configuration', 'Configuration', 'gear'],
  ['compatibility', 'Compatibility', 'puzzle'],
  ['faq', 'FAQ', 'question'],
  ['building', 'Building from source', 'hammer'],
  ['support', 'Support', 'bubble'],
];

const badges = [
  ['curseforge', 'platform', { platform: 'curseforge' }],
  ['github', 'platform', { platform: 'github' }],
  ['fabric', 'loader', { loader: 'fabric' }],
  ['forge', 'loader', { loader: 'forge' }],
  ['neoforge', 'loader', { loader: 'neoforge' }],
  ['requires-farmers-delight', 'requires', { name: "Farmer's Delight" }],
  ['lts-1.20.1', 'lts', { versions: '1.20.1' }],
  ['lts-1.21.1', 'lts', { versions: '1.21.1' }],
  ['lts-26.x', 'lts', { versions: '26.x' }],
];

// Every item gets a 64 px icon for the tables in the README and on the CurseForge page, straight from its in-game texture.
const TEXTURES = path.join(REPO, 'common/src/main/resources/assets/hostsdelight/textures');
const items = fs.readdirSync(path.join(TEXTURES, 'item')).filter((f) => f.endsWith('.png')).map((f) => f.slice(0, -4));
// These are 3D models in the game, so they are drawn by hand here.
const drawn = [['supper_table', 'table'], ['dining_chair', 'chair'], ['candelabra', 'candelabra'], ['dinner_bell', 'bell']];

const jobs = [
  { page: 'icon.html', query: { scale: 16 }, out: 'icon.png' },
  { page: 'icon.html', query: { scale: 16 }, out: 'icon.gif' },
  { page: 'icon.html', query: { scale: 8 }, out: '../common/src/main/resources/hostsdelight.png' },
  { page: 'logo.html', out: 'logo.gif' },
  { page: 'logo.html', out: 'logo.png' },
  { page: 'banner.html', out: 'banner.gif' },
  { page: 'banner.html', out: 'banner.png' },
  { page: 'first-dinner.html', out: 'first-dinner.gif' },
  { page: 'guests.html', out: 'guests.gif' },
  { page: 'footer.html', out: 'footer.gif' },
  ...headers.map(([file, title, icon]) => ({ page: 'header.html', query: { title, icon }, out: `headers/${file}.gif` })),
  ...badges.map(([file, kind, q]) => ({ page: 'badge.html', query: { kind, ...q }, out: `badges/${file}.png` })),
  ...items.map((item) => ({ page: 'item.html', query: { texture: 'item/' + item }, out: `items/${item}.png` })),
  ...drawn.map(([item, sprite]) => ({ page: 'item.html', query: { sprite }, out: `items/${item}.png` })),
];

/** Puts PNG frames into one looping GIF. Only what changed since the last frame is stored. */
function gif(frames, delay) {
  const { GIFEncoder, quantize, applyPalette } = require('gifenc');
  const { PNG } = require('pngjs');
  const pngs = frames.map((f) => PNG.sync.read(f));
  const { width, height } = pngs[0];
  const CLEAR = 255;
  // One palette for the whole loop, so that colours don't flicker. The last entry means "see-through".
  const all = new Uint8Array(pngs.reduce((n, p) => n + p.data.length, 0));
  pngs.reduce((at, p) => { all.set(p.data, at); return at + p.data.length; }, 0);
  const palette = quantize(all, 254);
  while (palette.length < 256) palette.push([0, 0, 0]);
  const enc = GIFEncoder();
  let last = null;
  pngs.forEach((p, k) => {
    const index = applyPalette(p.data, palette.slice(0, 255));
    const out = new Uint8Array(index);
    for (let i = 0; i < index.length; i++) if (p.data[i * 4 + 3] < 128 || (last && last[i] === index[i])) out[i] = CLEAR;
    enc.writeFrame(out, width, height, { palette: k === 0 ? palette : undefined, delay, transparent: true, transparentIndex: CLEAR, dispose: 1, repeat: 0 });
    last = index;
  });
  enc.finish();
  return Buffer.from(enc.bytes());
}

async function render(page, job) {
  const url = new URL('file://' + path.join(ROOT, 'src', job.page));
  for (const [k, v] of Object.entries(job.query || {})) url.searchParams.set(k, v);
  await page.goto(url.href);
  await page.waitForSelector('body[data-ready="1"]', { timeout: 15000 });
  const art = page.locator('#art');
  let data = await art.screenshot({ omitBackground: true });
  if (job.out.endsWith('.gif')) {
    const { frames, delay } = await page.evaluate(() => window.LOOP);
    const shots = [data];
    for (let k = 1; k < frames; k++) {
      await page.evaluate((n) => window.show(n), k);
      shots.push(await art.screenshot({ omitBackground: true }));
    }
    data = gif(shots, delay);
  }
  const out = path.resolve(ROOT, job.out);
  fs.mkdirSync(path.dirname(out), { recursive: true });
  fs.writeFileSync(out, data);
  console.log('rendered', path.relative(REPO, out), Math.ceil(data.length / 1024) + ' KB');
}

(async () => {
  const filter = process.argv[2];
  const todo = filter === 'sprites'
    ? [{ page: 'sprites.html', out: 'build/sprites.png' }]
    : jobs.filter((j) => !filter || j.out.includes(filter));
  // File access lets the pages read the mod's own textures.
  const browser = await chromium.launch({ args: ['--allow-file-access-from-files'] });
  let failed = false;
  await Promise.all(Array.from({ length: Math.min(TABS, todo.length) }, async () => {
    const page = await browser.newPage({ viewport: { width: 2000, height: 1200 }, deviceScaleFactor: 1 });
    page.on('pageerror', (e) => { failed = true; console.error('page error:', page.url(), e.message); });
    page.on('console', (m) => { if (m.type() === 'error') { failed = true; console.error('console:', page.url(), m.text()); } });
    while (todo.length) await render(page, todo.shift());
  }));
  await browser.close();
  if (failed) process.exit(1);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
