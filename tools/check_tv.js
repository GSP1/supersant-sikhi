#!/usr/bin/env node
/* Draws the TV page with the messages the app really sends (run ./gradlew testDebugUnitTest first), checks that
   nothing overflows the screen, and that every right answer has its star.
   usage: node tools/check_tv.js   ->  app/build/tv/*.png */
const { chromium } = require('playwright'), fs = require('fs'), path = require('path'), http = require('http');
const root = path.resolve(__dirname, '..'), dir = path.join(root, 'app/build/tv');
const type = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.woff2': 'font/woff2', '.webp': 'image/webp', '.png': 'image/png', '.ogg': 'audio/ogg' };
const server = http.createServer((q, r) => {
  const f = path.join(root, 'tv', decodeURIComponent(q.url.split('?')[0]).replace(/\/$/, '/index.html'));
  fs.readFile(f, (e, b) => { r.writeHead(e ? 404 : 200, { 'content-type': type[path.extname(f)] || 'text/plain', 'content-security-policy': "default-src 'self'; style-src 'self' 'unsafe-inline'" }); r.end(b); });
}).listen(0, async () => {
  const url = `http://localhost:${server.address().port}/?local=1`, bad = [];
  const browser = await chromium.launch(), read = n => JSON.parse(fs.readFileSync(path.join(dir, n)));
  await Promise.all(fs.readdirSync(dir).filter(f => /^\d.*json$/.test(f)).map(async f => {
    const page = await browser.newPage({ viewport: { width: 1920, height: 1080 } });
    page.on('pageerror', e => bad.push(`${f}: ${e}`)); page.on('console', c => { if (c.type() === 'error' && !/favicon/.test(c.text() + c.location().url)) bad.push(`${f}: ${c.text()}`); }); page.on('requestfailed', q => bad.push(`${f}: ${q.url()}`));
    page.on('response', r => { if (r.status() >= 400 && !/favicon/.test(r.url())) bad.push(`${f}: ${r.status()} ${r.url()}`); });
    await page.goto(url); await page.evaluate(m => { window.SuperSant.show(m); }, read(f)); await page.waitForTimeout(1600);
    const over = await page.evaluate(() => [...document.querySelectorAll('h1,h2,p,.opt,.n,.team,.life,.step,.stars')].filter(e => {
      const r = e.getBoundingClientRect(); return r.height && getComputedStyle(e).visibility !== 'hidden' && (r.left < 0 || r.top < 20 || r.right > 1921 || r.bottom > 1062);
    }).map(e => `${e.className || e.tagName} ${Math.round(e.getBoundingClientRect().top)}-${Math.round(e.getBoundingClientRect().bottom)}`));
    // and nothing may spill out of the box or bar it sits in
    over.push(...await page.evaluate(() => [...document.querySelectorAll('.side, .right, .ask .bar, .opt, .row')].flatMap(b => {
      const o = b.getBoundingClientRect(); return [...b.querySelectorAll('h1,h2,p,em,.share,.life,.team,.step')].filter(e => { const r = e.getBoundingClientRect(); return r.height && (r.top < o.top || r.bottom > o.bottom || r.left < o.left || r.right > o.right); }).map(e => `${e.className || e.tagName} out of ${b.className}`);
    })));
    const bare = await page.evaluate(m => {
      if (!m.ladder || m.screen === 'turn') return '';
      const n = document.querySelectorAll('.step .star, .stars .won').length, want = m.screen === 'game' ? m.done : m.index;
      return n === want ? '' : `${n} stars, not ${want}`;
    }, read(f));
    const over2 = await page.evaluate(() => { // words must not run under a hero
      const box = e => e.getBoundingClientRect();
      return [...document.querySelectorAll('.end .txt > *')].filter(e => { const p = document.querySelector('.pair'); return p && box(e).bottom > box(p).top + 6; }).map(e => `${e.tagName} under the heroes`);
    });
    over.push(...over2);
    if (bare) bad.push(`${f} shows ${bare}`);
    if (over.length) bad.push(`${f} runs off the screen: ${over}`);
    await page.screenshot({ path: path.join(dir, f.replace('json', 'png')) }); await page.close();
  }));
  await browser.close(); server.close();
  console.log(bad.length ? bad.join('\n') : 'TV page: all good'); process.exit(bad.length ? 1 : 0);
});
