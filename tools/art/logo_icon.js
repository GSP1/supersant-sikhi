/* Draws the title lettering and the launcher icon.
   node tools/art/logo_icon.js            (needs Playwright's Chromium)
   The cast themselves are 3D renders: see cutout.py. */
const fs = require('fs'), path = require('path');
const { chromium } = require('playwright');
const ROOT = path.resolve(__dirname, '../..'), res = path.join(ROOT, 'app/src/main/res/drawable-nodpi'), tv = path.join(ROOT, 'tv/img');

(async () => {
  const b = await chromium.launch(), page = await b.newPage();
  // Icon: Veer from the shield up. Launchers may crop to the middle 66 of 108, so his face sits inside that.
  const veer = fs.readFileSync(path.join(ROOT, 'art-src/veer_idle.png')).toString('base64');
  await page.setViewportSize({ width: 432, height: 432 });
  await page.setContent(`<body style="margin:0;overflow:hidden"><img src="data:image/png;base64,${veer}" style="position:absolute;width:520px;left:-44px;top:62px">`);
  await page.waitForFunction(() => document.images[0].complete);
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
  await b.close();
})();
