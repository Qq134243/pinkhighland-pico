// 生成 App 图标：酒红底 + 香槟金家徽盾（不画外圈：VibeLab 规范要求图标不自带边框，圆形由系统裁切）（取自 Helbron Cedner 家徽，去掉底下的签名）。
// 输出：
//   res/drawable/icon_3d_layer_0.png  3D 图标背景层（圆盘）
//   res/drawable/icon_3d_layer_1.png  3D 图标前景层（盾，透明底）
//   res/drawable/icon_3d_sdf_0.png    背景层遮罩（白色圆）
//   res/drawable/icon_3d_sdf_1.png    前景层遮罩（白色盾形）
//   res/mipmap-xxxhdpi/ic_spatial_launcher.png、res/drawable/ic_launcher_foreground.png  平面图标
//   tools/materials/icon-1024.jpg     VibeLab 作品图标（1024×1024 JPG）
import { createRequire } from 'node:module';
import { mkdirSync } from 'node:fs';
import { join } from 'node:path';
import { homedir } from 'node:os';

const require = createRequire((process.env.MANOR_WEB || process.env.HOME + '/haochen/Pink Highland云参观') + '/tools/package.json');
const sharp = require('sharp');
const P = join(homedir(), 'pinkhighland-pico');
const RES = join(P, 'app/src/main/res');
const OUT = join(P, 'tools/materials'); mkdirSync(OUT, { recursive: true });

const GOLD_A = '#f3dcaa', GOLD_B = '#c99a52';
const N = 1024;

// 1) 家徽只取盾（原图 518×560，下方 ~120px 是签名）
const crest = join(P, 'app/src/main/assets/brand/crest.webp');
const SH = 510; // 盾在 1024 画布上的高度（四角落在 80% 安全圆内）
const sw = Math.round(518 * SH / 432);
// 线稿的不透明度（单通道 raw）
const mraw = await sharp(crest).extract({ left: 0, top: 0, width: 518, height: 432 }).resize(sw, SH).extractChannel(3).raw().toBuffer();
const RAW1 = { raw: { width: sw, height: SH, channels: 1 } };
// 香槟金渐变（RGB raw）+ 线稿做 alpha
const goldSvg = Buffer.from(`<svg xmlns="http://www.w3.org/2000/svg" width="${sw}" height="${SH}"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${GOLD_A}"/><stop offset="1" stop-color="${GOLD_B}"/></linearGradient></defs><rect width="100%" height="100%" fill="url(#g)"/></svg>`);
const goldRaw = await sharp(goldSvg).removeAlpha().raw().toBuffer();
const rgba = Buffer.alloc(sw * SH * 4);
for (let i = 0; i < sw * SH; i++) { rgba[i * 4] = goldRaw[i * 3]; rgba[i * 4 + 1] = goldRaw[i * 3 + 1]; rgba[i * 4 + 2] = goldRaw[i * 3 + 2]; rgba[i * 4 + 3] = mraw[i]; }
const shield = await sharp(rgba, { raw: { width: sw, height: SH, channels: 4 } }).png().toBuffer();
const shieldLeft = Math.round((N - sw) / 2), shieldTop = Math.round((N - SH) / 2) + 10;

// 2) 背景圆盘
const disc = (size, ring = false, square = false) => Buffer.from(`<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 1024 1024">
  <defs><radialGradient id="r" cx="0.45" cy="0.38" r="0.7"><stop offset="0" stop-color="#6b2d3b"/><stop offset="0.6" stop-color="#3a1922"/><stop offset="1" stop-color="#1f0d13"/></radialGradient>
  <linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${GOLD_A}"/><stop offset="1" stop-color="${GOLD_B}"/></linearGradient></defs>
  ${square ? '<rect width="1024" height="1024" fill="url(#r)"/>' : '<circle cx="512" cy="512" r="512" fill="url(#r)"/>'}
  ${ring ? '<circle cx="512" cy="512" r="468" fill="none" stroke="url(#g)" stroke-width="9"/><circle cx="512" cy="512" r="448" fill="none" stroke="url(#g)" stroke-opacity="0.45" stroke-width="2.5"/>' : ''}
</svg>`);

await sharp(disc(N)).png().toFile(join(RES, 'drawable/icon_3d_layer_0.png'));
await sharp({ create: { width: N, height: N, channels: 4, background: { r: 0, g: 0, b: 0, alpha: 0 } } })
  .composite([{ input: shield, left: shieldLeft, top: shieldTop }]).png().toFile(join(RES, 'drawable/icon_3d_layer_1.png'));

// 3) 遮罩（白色形状，边缘略微羽化，和模板一致）
const whiteCircle = Buffer.from(`<svg xmlns="http://www.w3.org/2000/svg" width="${N}" height="${N}"><rect width="100%" height="100%" fill="#000"/><circle cx="512" cy="512" r="500" fill="#fff"/></svg>`);
await sharp(whiteCircle).blur(6).png().toFile(join(RES, 'drawable/icon_3d_sdf_0.png'));
// 盾的实心轮廓：从画布边缘做泛洪，碰不到的地方就是盾的内部
const W2 = sw + 8, H2 = SH + 8, out = new Uint8Array(W2 * H2), wall = (x, y) => { const xx = x - 4, yy = y - 4; return xx >= 0 && yy >= 0 && xx < sw && yy < SH && mraw[yy * sw + xx] > 24; };
const seen = new Uint8Array(W2 * H2), q = [0]; seen[0] = 1;
while (q.length) { const i = q.pop(), x = i % W2, y = (i - x) / W2; for (const [dx, dy] of [[1,0],[-1,0],[0,1],[0,-1]]) { const nx = x + dx, ny = y + dy; if (nx < 0 || ny < 0 || nx >= W2 || ny >= H2) continue; const j = ny * W2 + nx; if (seen[j] || wall(nx, ny)) continue; seen[j] = 1; q.push(j); } }
for (let i = 0; i < out.length; i++) out[i] = seen[i] ? 0 : 255;
const solid = await sharp(Buffer.from(out), { raw: { width: W2, height: H2, channels: 1 } }).extract({ left: 4, top: 4, width: sw, height: SH }).png().toBuffer();
await sharp({ create: { width: N, height: N, channels: 3, background: '#000' } })
  .composite([{ input: await sharp(solid).toColourspace('b-w').png().toBuffer(), left: shieldLeft, top: shieldTop }])
  .blur(4).png().toFile(join(RES, 'drawable/icon_3d_sdf_1.png'));

// 4) 平面图标（1424 与 1024）
const flat = async (size) => sharp(disc(size, false, true)).composite([{
  input: await sharp(shield).resize(Math.round(sw * size / N), Math.round(SH * size / N)).toBuffer(),
  left: Math.round(shieldLeft * size / N), top: Math.round(shieldTop * size / N),
}]).png().toBuffer();
const f1424 = await flat(1424);
await sharp(f1424).toFile(join(RES, 'mipmap-xxxhdpi/ic_spatial_launcher.png'));
await sharp(f1424).toFile(join(RES, 'drawable/ic_launcher_foreground.png'));
// VibeLab 图标：正方形满底 JPG，和平面图标同一张
await sharp(await flat(N)).flatten({ background: '#1f0d13' }).jpeg({ quality: 92 }).toFile(join(OUT, 'icon-1024.jpg'));
console.log('icons written');
