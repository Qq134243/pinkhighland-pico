// 生成 VibeLab 平台素材（按比赛规范）：
//   poster-2560x1440.jpg   宣传海报 16:9（≤5MB）
//   poster-1024.jpg        宣传海报 1:1（≤5MB）
//   detail-1..5-2560x1440.jpg  详情页图 16:9（≤5MB）
// 背景：网页版庄园高画质渲染（bg-*.jpg）与模拟器空间截图（shots/*.png，2560×1440）。文字用 App 同款字体。
// 用法：node tools/materials/make-materials.mjs
import { writeFileSync, readFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';
const WEB = process.env.MANOR_WEB || process.env.HOME + '/haochen/Pink Highland云参观';
const ROOT = new URL('../..', import.meta.url).pathname.replace(/\/$/, '');  // 仓库根目录
const { launch, sleep } = await import(join(WEB, 'tools/cdp.mjs'));
const D = ROOT + '/tools/materials';
const FONT = ROOT + '/app/src/main/res/font';
const b64 = (f) => 'data:' + (f.endsWith('.png') ? 'image/png' : f.endsWith('.webp') ? 'image/webp' : 'image/jpeg') + ';base64,' + readFileSync(f).toString('base64');
const font = (f) => 'data:font/ttf;base64,' + readFileSync(join(FONT, f)).toString('base64');
const crest = b64(ROOT + '/app/src/main/assets/brand/crest.webp');

const css = `
@font-face{font-family:Cinzel;src:url(${font('cinzel_regular.ttf')})}
@font-face{font-family:Cinzel;font-weight:600;src:url(${font('cinzel_semibold.ttf')})}
@font-face{font-family:Corm;src:url(${font('cormorant_regular.ttf')})}
@font-face{font-family:Corm;font-style:italic;src:url(${font('cormorant_italic.ttf')})}
*{margin:0;box-sizing:border-box}
body{background:#1f0d13;color:#e8c791;font-family:Corm,"Songti SC","STSong",serif;overflow:hidden}
.bg{position:absolute;inset:0;background-size:cover;background-position:center}
.shade{position:absolute;inset:0}
.gold{color:#e8c791}
.crest{filter:sepia(1) saturate(2.2) hue-rotate(-8deg) brightness(1.05)}
.cap{position:absolute;left:0;right:0;bottom:0;padding:48px 96px 56px;background:linear-gradient(to top,rgba(31,13,19,.94),rgba(31,13,19,.82) 70%,rgba(31,13,19,0));}
.cap h2{font-family:"Songti SC","STSong",serif;font-weight:600;font-size:64px;letter-spacing:4px;color:#f3dcaa}
.cap p{font-family:"Songti SC","STSong",serif;font-size:36px;margin-top:14px;color:#e8c791cc}
.tag{position:absolute;top:56px;left:96px;font-family:Cinzel;letter-spacing:8px;font-size:30px;color:#e8c791d0}
`;
const page = (w, h, inner) => `<!doctype html><html><head><meta charset="utf-8"><style>${css}html,body{width:${w}px;height:${h}px}</style></head><body>${inner}</body></html>`;

const jobs = [];
// 宽幅海报：VibeLab 要求海报来自 App 运行实拍——用模拟器里进庄园第一眼（前院正面 + 导览板）
jobs.push(['poster-2560x1440.jpg', 2560, 1440, `
  <div class="bg" style="background-image:url(${b64(join(D, 'shot-forecourt.png'))})"></div>
  <div class="shade" style="background:linear-gradient(to bottom,rgba(31,13,19,.55),rgba(31,13,19,0) 14%)"></div>
  <div class="tag">PINKHIGHLAND MANOR</div>`]);
// 方形海报
jobs.push(['poster-1024.jpg', 1024, 1024, `
  <div class="bg" style="background-image:url(${b64(ROOT + '/app/src/main/assets/brand/cover-night.jpg')});background-position:50% 60%"></div>
  <div class="shade" style="background:linear-gradient(to bottom,rgba(31,13,19,.55),rgba(31,13,19,0) 30%,rgba(31,13,19,0) 50%,rgba(31,13,19,.92) 80%)"></div>
  <img class="crest" src="${crest}" style="position:absolute;left:452px;top:46px;width:120px">
  <div style="position:absolute;left:0;right:0;bottom:70px;text-align:center">
    <div style="font-family:Cinzel;font-size:24px;letter-spacing:9px">THE HOUSE OF PINKHIGHLAND</div>
    <div style="font-family:'Songti SC','STSong',serif;font-weight:600;font-size:76px;letter-spacing:8px;margin-top:16px;color:#f3dcaa">庄园 · 空间藏馆</div>
    <div style="font-family:Corm;font-style:italic;font-size:34px;margin-top:10px">An Evening at the Manor</div>
  </div>`]);
// 详情页图
const details = [
  ['detail-1-2560x1440.jpg', 'shot-library.png', '走进庄园 · 书房与制表室', '9 件写实级 3D 古董立在胡桃木展台上，点一件就在它上方展开来历'],
  ['detail-2-2560x1440.jpg', 'shot-windows.png', '多窗口藏馆', '大厅、藏馆手册、AI 管家排在身边，藏品一件件拿出来并排细看'],
  ['detail-3-2560x1440.jpg', 'shot-walk.png', '31 处可以走到的 360° 站点', '地上的金色光圈与悬浮金菱形就是路；转身、换厅室都在胸前的导览板上'],
  ['detail-4-2560x1440.jpg', 'shot-relic.png', '拿在手里看', '在大厅正中拿在手里：拖动转一圈、双手缩放、一键复位，金器与宝石在影棚光下见细节'],
  ['detail-5-2560x1440.jpg', 'shot-keepsake.png', '纪念卡', '为今天的相遇写一页观展手记：选一件藏品、换一句手记、署上名字，存进头显相册'],
];
for (const [out, img, h, p] of details) {
  const f = join(D, img); if (!existsSync(f)) { console.log('缺少截图', img); continue; }
  jobs.push([out, 2560, 1440, `<div class="bg" style="background-image:url(${b64(f)})"></div><div class="tag">PINKHIGHLAND MANOR</div><div class="cap"><h2>${h}</h2><p>${p}</p></div>`]);
}

const b = await launch({ port: 9500 + Math.floor(Math.random() * 300), width: 2560, height: 1440 });
for (const [out, w, h, inner] of jobs) {
  const html = join(D, '.page.html'); writeFileSync(html, page(w, h, inner));
  await b.send('Emulation.setDeviceMetricsOverride', { width: w, height: h, deviceScaleFactor: 1, mobile: false });
  await b.goto('file://' + html); await sleep(1500);
  const r = await b.send('Page.captureScreenshot', { format: 'jpeg', quality: 90, clip: { x: 0, y: 0, width: w, height: h, scale: 1 } });
  writeFileSync(join(D, out), Buffer.from(r.data, 'base64'));
  console.log(out, (Buffer.from(r.data, 'base64').length / 1e6).toFixed(2) + 'MB');
}
await b.close();
