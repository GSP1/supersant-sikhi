/* Draws the cast as flat cut-paper SVGs and renders them to WebP for the app and the TV page.
   node tools/art/characters.js            (needs Playwright's Chromium) */
const fs = require('fs'), path = require('path');
const ROOT = path.resolve(__dirname, '../..');

const INK = '#2B1220';
const limb = (d, w, c) => `<path d="${d}" fill="none" stroke="${c}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"/>`;
const p = (d, f, x = '') => `<path d="${d}" fill="${f}" ${x}/>`;
const line = (d, c, w) => `<path d="${d}" fill="none" stroke="${c}" stroke-width="${w}" stroke-linecap="round"/>`;

function face(mood, skin, dark, cheek, lashes) {
  const eye = (x) => {
    if (mood === 'happy') return line(`M${x - 21} 340 Q${x} 312 ${x + 21} 340`, INK, 11);
    const lx = mood === 'think' ? 6 : 0, ly = mood === 'think' ? -9 : 0;
    return `<ellipse cx="${x}" cy="334" rx="25" ry="29" fill="#fff"/><circle cx="${x + lx}" cy="${336 + ly}" r="18" fill="${INK}"/><circle cx="${x + lx + 6}" cy="${329 + ly}" r="6" fill="#fff"/>`;
  };
  const brow = {
    idle: `M224 292 Q248 278 272 290|M328 290 Q352 278 376 292`,
    happy: `M224 288 Q248 272 272 285|M328 285 Q352 272 376 288`,
    think: `M224 280 Q248 262 274 276|M328 292 Q352 286 376 294`,
    oops: `M224 296 Q246 280 272 282|M328 282 Q354 280 376 296`,
  }[mood].split('|').map(d => line(d, INK, 11)).join('');
  const mouth = {
    idle: `${p('M262 392 Q300 402 338 392 Q332 434 300 434 Q268 434 262 392Z', '#7A1B2B')}${p('M268 394 Q300 402 332 394 L330 404 Q300 411 270 404Z', '#fff')}`,
    happy: `${p('M250 382 Q300 396 350 382 Q346 446 300 446 Q254 446 250 382Z', '#7A1B2B')}${p('M257 385 Q300 397 343 385 L341 399 Q300 409 259 399Z', '#fff')}${p('M272 432 Q300 412 328 432 Q316 446 300 446 Q284 446 272 432Z', '#E8697A')}`,
    think: line('M276 408 Q300 398 322 408', INK, 10),
    oops: line('M272 416 Q286 400 300 411 Q314 422 328 406', INK, 10),
  }[mood];
  return `<ellipse cx="178" cy="346" rx="23" ry="30" fill="${dark}"/><ellipse cx="422" cy="346" rx="23" ry="30" fill="${dark}"/>
    ${p('M180 300 Q180 220 300 220 Q420 220 420 300 Q424 396 378 438 Q342 470 300 470 Q258 470 222 438 Q176 396 180 300Z', skin)}
    <ellipse cx="214" cy="384" rx="24" ry="16" fill="${cheek}"/><ellipse cx="386" cy="384" rx="24" ry="16" fill="${cheek}"/>
    ${eye(248)}${eye(352)}${brow}
    ${lashes ? line('M222 322 L208 312 M220 336 L204 332 M378 322 L392 312 M380 336 L396 332', INK, 7) + '<circle cx="178" cy="384" r="9" fill="#F7C64B"/><circle cx="422" cy="384" r="9" fill="#F7C64B"/>' : ''}
    ${line('M292 366 Q300 374 310 366', dark, 9)}${mouth}`;
}

/* A little stitched diamond, the game's emblem. */
function diamond(cx, cy, r, a, b, c) {
  let s = '';
  const n = 9, u = (2 * r) / n;
  for (let i = 0; i < n; i++) {
    const y = cy - r + (i + 0.5) * u, h = r - Math.abs(y - cy);
    if (h < 2) continue;
    const col = Math.abs(i - 4) < 2 ? b : a;
    s += line(`M${cx - h} ${y} H${cx - 3}`, col, u * 0.66) + line(`M${cx + 3} ${y} H${cx + h}`, c, u * 0.66);
  }
  return s;
}

const ARMS = {   // [upper-left limb, hand, upper-right limb, hand] paths; right side of picture is the hero's left
  idle: { l: 'M178 556 Q112 600 150 664', lh: [160, 668], r: 'M422 556 Q488 600 450 664', rh: [440, 668] },
  happy: { l: 'M178 556 Q112 600 150 664', lh: [160, 668], r: 'M424 552 Q520 520 512 402', rh: [511, 376] },
  think: { l: 'M178 556 Q120 620 190 676', lh: [204, 680], r: 'M422 560 Q500 640 420 560', rh: [392, 478] },
  oops: { l: 'M178 556 Q92 566 74 484', lh: [70, 464], r: 'M422 556 Q508 566 526 484', rh: [530, 464] },
};

function body(mood, c) {
  const a = ARMS[mood];
  const rArm = mood === 'think' ? 'M424 560 Q520 640 408 516' : a.r;
  const kara = (h, dx, dy, rot) => `<g transform="translate(${h[0] + dx} ${h[1] + dy}) rotate(${rot})"><rect x="-27" y="-7" width="54" height="14" rx="7" fill="#C9D3DC"/><rect x="-27" y="-7" width="54" height="5" rx="2.5" fill="#F3F7FA"/></g>`;
  const karaPos = { idle: [10, -28, -8], happy: [1, 32, 4], think: [18, 34, -38], oops: [-6, 30, -12] }[mood];
  return `${c.cape ? p('M196 500 Q90 560 60 720 L540 720 Q510 560 404 500Z', c.cape) + p('M196 500 Q150 580 146 720 L454 720 Q450 580 404 500Z', c.capeIn) : ''}
    ${p('M262 440 H338 V512 H262Z', c.dark)}
    ${p('M246 492 Q170 502 152 570 L160 720 H440 L448 570 Q430 502 354 492 Q300 532 246 492Z', c.kurta)}
    ${line('M300 520 V716', c.kurtaDark, 5)}
    ${p('M246 492 Q300 532 354 492 L346 520 Q300 552 254 520Z', c.kurtaDark)}
    ${c.emblem || ''}
    ${limb(a.l, 64, c.kurta)}${limb(rArm, 64, c.kurta)}
    ${line(mood === 'oops' ? 'M190 584 Q140 590 112 560' : 'M188 594 Q164 614 180 646', c.kurtaDark, 5)}
    <circle cx="${a.lh[0]}" cy="${a.lh[1]}" r="33" fill="${c.skin}"/>
    <circle cx="${a.rh[0]}" cy="${a.rh[1]}" r="33" fill="${c.skin}"/>
    ${kara(a.rh, ...karaPos)}`;
}

const VEER = { skin: '#C98A5B', dark: '#AC6E43', cheek: '#D9785A', kurta: '#FFF6E6', kurtaDark: '#E5D3B6', cape: '#24296B', capeIn: '#1B1F54',
  emblem: diamond(300, 606, 46, '#F06A1D', '#DB2469', '#F7A81B') };
const NOOR = { skin: '#D9A06F', dark: '#BC8152', cheek: '#E58A70', kurta: '#4FB3BF', kurtaDark: '#358F9B', cape: '#A91550', capeIn: '#7F0F3C', lashes: true,
  emblem: diamond(300, 606, 46, '#FFF6E6', '#F7A81B', '#FFF6E6') };
const BIBI = { skin: '#C48E64', dark: '#A8724A', cheek: '#D27E62', kurta: '#7FB59A', kurtaDark: '#5F957B' };

const patka = (m, d) => `
  ${p('M166 306 Q158 196 226 154 Q262 134 300 134 Q338 134 374 154 Q442 196 434 306 Q400 252 300 250 Q200 252 166 306Z', m)}
  ${p('M166 306 Q200 252 300 250 Q400 252 434 306 L430 276 Q392 226 300 224 Q208 226 170 276Z', d)}
  ${line('M300 224 Q286 188 268 164', d, 6)}${line('M300 224 Q314 188 332 164', d, 6)}
  ${p('M240 142 Q232 74 300 66 Q368 74 360 142 Q330 168 300 168 Q270 168 240 142Z', m)}
  ${p('M240 134 Q300 164 360 134 L360 148 Q330 172 300 172 Q270 172 240 148Z', d)}
  ${line('M272 84 Q290 98 296 122', d, 6)}${line('M330 88 Q316 100 312 122', d, 6)}`;

/* Dastaar: wraps crossing over the forehead, each larh a band of the same cloth. */
const dastaar = (m, d, l) => `
  ${p('M158 312 Q118 210 176 136 Q222 78 300 76 Q378 78 424 136 Q482 210 442 312 Q420 272 300 222 Q180 272 158 312Z', m)}
  ${p('M158 312 Q180 272 300 222 L316 200 Q176 232 146 268 Q148 292 158 312Z', d)}
  ${p('M442 312 Q420 272 300 222 L290 196 Q424 232 454 268 Q452 292 442 312Z', l)}
  ${line('M146 262 Q180 212 330 176', d, 6)}${line('M148 224 Q190 172 340 148', d, 6)}${line('M164 178 Q214 132 344 120', d, 6)}
  ${line('M452 254 Q420 214 334 176', d, 6)}${line('M448 214 Q414 172 344 148', d, 6)}${line('M430 168 Q396 134 344 120', d, 6)}
  ${line('M206 122 Q262 92 340 94', d, 6)}`;

function bibi() {
  const c = BIBI;
  return `${p('M150 300 Q138 130 300 120 Q462 130 450 300 Q470 470 520 720 H80 Q130 470 150 300Z', '#E9799B')}
    ${p('M262 440 H338 V512 H262Z', c.dark)}
    ${p('M246 492 Q170 502 152 570 L150 720 H450 L448 570 Q430 502 354 492 Q300 532 246 492Z', c.kurta)}
    ${face('idle', c.skin, c.dark, c.cheek)}
    ${p('M172 330 Q168 214 300 206 Q432 214 428 330 Q404 262 304 250 Q200 262 172 330Z', '#ECE7E4')}
    ${line('M300 208 V250', '#CFC7C4', 5)}
    ${p('M140 340 Q126 126 300 118 Q474 126 460 340 Q452 420 476 520 Q430 500 424 430 Q440 230 300 214 Q160 230 176 430 Q170 500 124 520 Q148 420 140 340Z', '#F08FAD')}
    ${line('M176 430 Q160 230 300 214 Q440 230 424 430', '#FFF6E6', 9)}
    <g fill="none" stroke="${INK}" stroke-width="8"><circle cx="248" cy="336" r="40"/><circle cx="352" cy="336" r="40"/><path d="M288 332 Q300 324 312 332"/></g>
    ${p('M176 430 Q160 560 250 640 Q330 690 452 640 L456 700 Q300 740 190 660 Q110 590 124 520 Q170 500 176 430Z', '#F08FAD')}
    ${line('M182 470 Q180 560 262 622 Q340 668 452 624', '#FFF6E6', 9)}`;
}

const svg = inner => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 600 720">${inner}</svg>`;
const cast = {};
for (const m of ['idle', 'think', 'happy', 'oops']) {
  cast[`veer_${m}`] = svg(body(m, VEER).replace('<!--h-->', '') + face(m, VEER.skin, VEER.dark, VEER.cheek) + patka('#F06A1D', '#CF4F0C') + hand(m, VEER));
  cast[`noor_${m}`] = svg(body(m, NOOR) + face(m, NOOR.skin, NOOR.dark, NOOR.cheek, true) + dastaar('#DB2469', '#A91550', '#E84A85') + hand(m, NOOR));
}
cast.bibi = svg(bibi());
function hand(m, c) {   // when thinking, the hand rests in front of the chin
  if (m !== 'think') return '';
  return `<circle cx="392" cy="474" r="33" fill="${c.skin}"/>${line('M372 456 Q352 446 346 452', c.skin, 22)}`;
}

module.exports = { cast, diamond };
if (require.main === module) (async () => {
  const { chromium } = require('playwright');
  const b = await chromium.launch();
  const page = await b.newPage({ viewport: { width: 600, height: 720 } });
  const res = path.join(ROOT, 'app/src/main/res/drawable-nodpi'), tv = path.join(ROOT, 'tv/img');
  fs.mkdirSync(res, { recursive: true }); fs.mkdirSync(tv, { recursive: true });
  for (const [name, s] of Object.entries(cast)) {
    const data = await page.evaluate(async src => {
      const i = new Image(); i.src = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(src); await i.decode();
      const c = document.createElement('canvas'); c.width = 600; c.height = 720; c.getContext('2d').drawImage(i, 0, 0, 600, 720);
      return c.toDataURL('image/webp', 0.92);
    }, s);
    const buf = Buffer.from(data.split(',')[1], 'base64');
    fs.writeFileSync(path.join(res, name + '.webp'), buf); fs.writeFileSync(path.join(tv, name + '.webp'), buf);
  }
  // Launcher icon foreground: Veer inside the adaptive-icon safe zone, and the title lockup.
  await page.setViewportSize({ width: 432, height: 432 });
  const veer = cast.veer_idle.replace('<svg ', '<svg width="336" height="403" style="position:absolute;left:48px;top:66px" ');
  await page.setContent(`<body style="margin:0">${veer}</body>`);
  await page.screenshot({ path: path.join(res, 'icon_fg.png'), omitBackground: true });
  await page.setViewportSize({ width: 1200, height: 620 });
  const font = fs.readFileSync(path.join(ROOT, 'fonts-src/BalooPaaji2.ttf')).toString('base64');
  const engine = fs.readFileSync(path.join(ROOT, 'tv/phulkari.js'), 'utf8');
  await page.setContent(`<style>@font-face{font-family:B;src:url(data:font/ttf;base64,${font});font-weight:400 800}
    body{margin:0;font-family:B;font-weight:800;text-align:center}svg{position:absolute;left:0;top:0}</style>
    <svg width="1200" height="620" viewBox="0 0 1200 620">
      <defs><path id="a" d="M60 330 Q600 190 1140 330"/></defs>
      ${[18, 15, 12, 9, 6, 3].map(o => `<text font-size="262" fill="#5E1410" stroke="#5E1410" stroke-width="26" stroke-linejoin="round" transform="translate(0 ${o})" textLength="1050" lengthAdjust="spacingAndGlyphs" text-anchor="middle"><textPath href="#a" startOffset="50%">SuperSant</textPath></text>`).join('')}
      <text font-size="262" fill="#FFF9EF" stroke="#8E2A1C" stroke-width="20" paint-order="stroke" stroke-linejoin="round" textLength="1050" lengthAdjust="spacingAndGlyphs" text-anchor="middle"><textPath href="#a" startOffset="50%">SuperSant</textPath></text>
    </svg><canvas id="c" width="1200" height="620" style="position:absolute;left:0;top:0"></canvas><script>${engine}
      const x=c.getContext('2d');x.fillStyle='#5E1410';x.beginPath();x.roundRect(210,380,780,176,26);x.fill();x.fillStyle='#24296B';x.beginPath();x.roundRect(210,366,780,176,26);x.fill();
      const row={motif:1,colours:[0,2,1]};Phulkari.band(x,row,226,382,9,1);Phulkari.band(x,row,830,382,9,1);
      document.fonts.load('800 150px B').then(()=>{x.font='800 158px B';x.textAlign='center';x.fillStyle='#F7A81B';x.fillText('Sikhi',600,504);document.title='ok'});<\/script>`);
  await page.waitForFunction(() => document.title === 'ok');
  await page.screenshot({ path: path.join(res, 'logo.png'), omitBackground: true });
  fs.copyFileSync(path.join(res, 'logo.png'), path.join(tv, 'logo.png'));
  await b.close(); console.log(Object.keys(cast).join(' '));
})();
