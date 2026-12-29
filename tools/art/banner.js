#!/usr/bin/env node
/* Draws the wide picture Google TV shows on its home screen: res/drawable-xhdpi/banner.png (320 x 180). */
const { chromium } = require('playwright'), fs = require('fs'), path = require('path');
const root = path.resolve(__dirname, '../..'), logo = fs.readFileSync(path.join(root, 'tv/img/logo.png')).toString('base64');
(async () => {
  const b = await chromium.launch(), p = await b.newPage({ viewport: { width: 320, height: 180 } });
  await p.setContent(`<body style="margin:0;height:180px;display:flex;align-items:center;justify-content:center;background:radial-gradient(220px 150px at 50% 40%,#2450D6,#122C86 60%,#050A2B)"><img style="width:262px" src="data:image/png;base64,${logo}">`);
  await p.waitForTimeout(200);
  const out = path.join(root, 'app/src/main/res/drawable-xhdpi'); fs.mkdirSync(out, { recursive: true });
  await p.screenshot({ path: path.join(out, 'banner.png') }); await b.close();
})();
