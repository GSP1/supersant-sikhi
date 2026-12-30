/* Draws the title lettering. (The launcher icon is a vector: res/drawable/icon_front.xml.)
   node tools/art/logo.js            (needs Playwright's Chromium)
   The cast themselves are 3D renders: see cutout.py. */
const fs = require('fs'), path = require('path');
const { chromium } = require('playwright');
const ROOT = path.resolve(__dirname, '../..'), res = path.join(ROOT, 'app/src/main/res/drawable-nodpi'), tv = path.join(ROOT, 'tv/img');

(async () => {
  const b = await chromium.launch(), page = await b.newPage();
  await page.setViewportSize({ width: 1200, height: 620 });
  const font = fs.readFileSync(path.join(ROOT, 'fonts-src/BalooPaaji2.ttf')).toString('base64');
  await page.setContent(`<style>@font-face{font-family:B;src:url(data:font/ttf;base64,${font});font-weight:400 800}
    body{margin:0;font-family:B;font-weight:800;text-align:center}svg{position:absolute;left:0;top:0}</style>
    <svg width="1200" height="620" viewBox="0 0 1200 620">
      <defs><path id="a" d="M60 330 Q600 190 1140 330"/></defs>
      ${[18, 15, 12, 9, 6, 3].map(o => `<text font-size="262" fill="#5E1410" stroke="#5E1410" stroke-width="26" stroke-linejoin="round" transform="translate(0 ${o})" textLength="1050" lengthAdjust="spacingAndGlyphs" text-anchor="middle"><textPath href="#a" startOffset="50%">SuperSant</textPath></text>`).join('')}
      <text font-size="262" fill="#FFF9EF" stroke="#8E2A1C" stroke-width="20" paint-order="stroke" stroke-linejoin="round" textLength="1050" lengthAdjust="spacingAndGlyphs" text-anchor="middle"><textPath href="#a" startOffset="50%">SuperSant</textPath></text>
    </svg><canvas id="c" width="1200" height="620" style="position:absolute;left:0;top:0"></canvas><script>
      const x=c.getContext('2d');x.fillStyle='#5E1410';x.beginPath();x.roundRect(250,380,700,176,40);x.fill();x.fillStyle='#24296B';x.beginPath();x.roundRect(250,366,700,176,40);x.fill();
      x.fillStyle='#F7A81B';for(const o of [345,855]){x.save();x.translate(o-50,404);x.scale(4.2,4.2);x.fill(new Path2D('M12 1.5L15.1 8.3L22.5 9.2L17 14.2L18.5 21.5L12 17.9L5.5 21.5L7 14.2L1.5 9.2L8.9 8.3Z'));x.restore();}
      document.fonts.load('800 150px B').then(()=>{x.font='800 158px B';x.textAlign='center';x.fillStyle='#F7A81B';x.fillText('Sikhi',600,504);document.title='ok'});<\/script>`);
  await page.waitForFunction(() => document.title === 'ok');
  await page.screenshot({ path: path.join(res, 'logo.png'), omitBackground: true });
  fs.copyFileSync(path.join(res, 'logo.png'), path.join(tv, 'logo.png'));
  await b.close();
})();
