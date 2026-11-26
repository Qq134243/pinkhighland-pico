// 从网页版庄园渲染 360° 全景（等距柱状投影 equirect），给 PICO 沉浸模式当背景。
// 用法：先在网页项目根目录运行 `node serve.mjs 8090`，再：
//   node tools/panorama.mjs <输出目录> [dusk|night] [宽=4096] [面=2048] [站点id,...]
// 每个导览点渲染 6 个 90° 立方体面（走网页自己的后期：泛光、环境光遮蔽；去掉暗角），
// 在页面里拼成 equirect。图像中心 = 站点朝向（yaw），经度向右增加，纬度向上增加。
import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const WEB = process.env.MANOR_WEB || process.env.HOME + '/haochen/Pink Highland云参观';
const { launch, sleep } = await import(join(WEB, 'tools/cdp.mjs'));

const [out = 'panoramas', time = 'dusk', W = '4096', FACE = '2048', only = ''] = process.argv.slice(2);
mkdirSync(out, { recursive: true });
const face = Number(FACE), width = Number(W);

const b = await launch({ port: 9500 + Math.floor(Math.random() * 300), width: face, height: face });
await b.goto('http://localhost:8090/?q=high');
await b.waitFor('window.__tour && window.__tour.ready', 300000, 'ready');
await b.ev("document.querySelector('#enter').click(); document.querySelector('#begin').click(); document.querySelector('#loader').style.display='none'; true");
await sleep(1500);

// 站点：默认用网页的楼层导览点；环境变量 STOPS_FILE 可以给一份自定义机位（[{id,name,en,pos:[x,y,z],yaw}]）
const stops = process.env.STOPS_FILE ? JSON.parse((await import('node:fs')).readFileSync(process.env.STOPS_FILE, 'utf8'))
  : JSON.parse(await b.ev(`(async () => { const m = await import('./js/content.js'); return JSON.stringify(m.STOPS); })()`));
const want = only ? only.split(',') : stops.map((s) => s.id);

// 页面内：渲染 6 面并拼 equirect，返回 JPEG dataURL
const RENDER = (stop, W, F) => `(() => {
  const T = __tour, THREE = T.THREE, r = T.renderer, cam = T.camera, scene = T.scene;
  const S = ${JSON.stringify(stop)};
  T.setTime(${JSON.stringify(time)});
  T.teleport(S.pos[0], S.pos[1], S.pos[2], S.yaw, 0);
  return 'ok';
})()`;

const CAPTURE = (W, F) => `(() => {
  const T = __tour, THREE = T.THREE, r = T.renderer, cam = T.camera, scene = T.scene;
  const F = ${F}, W = ${W}, H = W / 2;
  const gl = r.getContext();
  // 找到后期合成器（main.js 里的 composer 没导出，从 renderer 上无法拿；用 bench 的路径：有 composer 时它渲染 composer）
  const composer = T.composer || null;
  const saved = { fov: cam.fov, aspect: cam.aspect, q: cam.quaternion.clone(), pr: r.getPixelRatio(), size: r.getSize(new THREE.Vector2()) };
  r.setPixelRatio(1); r.setSize(F, F, false);
  if (T.__composer) { T.__composer.setPixelRatio(1); T.__composer.setSize(F, F); }
  cam.fov = 90; cam.aspect = 1; cam.updateProjectionMatrix();
  // 发光点（烛火、灯泡）的屏幕尺寸跟画布高度和视角有关（main.js resize 里设的），拍立方体面时要按 90° 重算
  const gl0 = T.ctx && T.ctx.glows && T.ctx.glows.mat; const savedScale = gl0 ? gl0.uniforms.uScale.value : 0;
  if (gl0) gl0.uniforms.uScale.value = F * 0.5 / Math.tan(Math.PI / 4);
  const eye = cam.position.clone();
  const yaw = T.player.yaw !== undefined ? T.player.yaw : 0;
  // 站点朝向的前方向（Three 里相机默认看 -Z，yaw 绕 Y 轴）
  const fwd = new THREE.Vector3(0, 0, -1).applyAxisAngle(new THREE.Vector3(0, 1, 0), yaw);
  const right = new THREE.Vector3().crossVectors(fwd, new THREE.Vector3(0, 1, 0)).normalize();
  const up = new THREE.Vector3(0, 1, 0);
  const faces = [
    { f: fwd, u: up }, { f: right, u: up }, { f: fwd.clone().negate(), u: up }, { f: right.clone().negate(), u: up },
    { f: up, u: fwd.clone().negate() }, { f: up.clone().negate(), u: fwd },
  ];
  const m = new THREE.Matrix4();
  for (const fc of faces) {
    fc.r = new THREE.Vector3().crossVectors(fc.f, fc.u).normalize();
    m.makeBasis(fc.r, fc.u, fc.f.clone().negate());
    cam.quaternion.setFromRotationMatrix(m); cam.updateMatrixWorld(true);
    if (T.__composer) T.__composer.render(); else r.render(scene, cam);
    const px = new Uint8Array(F * F * 4);
    gl.readPixels(0, 0, F, F, gl.RGBA, gl.UNSIGNED_BYTE, px);
    fc.px = px;
  }
  // 拼 equirect（双线性采样）
  const cv = document.createElement('canvas'); cv.width = W; cv.height = H;
  const c2 = cv.getContext('2d'); const img = c2.createImageData(W, H); const o = img.data;
  const d = new THREE.Vector3();
  const sample = (fc, x, y, k) => {
    // x,y in [-1,1]；像素行是自下而上
    const fx = (x + 1) / 2 * F - 0.5, fy = (y + 1) / 2 * F - 0.5;
    const x0 = Math.max(0, Math.min(F - 1, Math.floor(fx))), y0 = Math.max(0, Math.min(F - 1, Math.floor(fy)));
    const x1 = Math.min(F - 1, x0 + 1), y1 = Math.min(F - 1, y0 + 1), ax = Math.max(0, Math.min(1, fx - x0)), ay = Math.max(0, Math.min(1, fy - y0));
    const p = fc.px; const i00 = (y0 * F + x0) * 4, i10 = (y0 * F + x1) * 4, i01 = (y1 * F + x0) * 4, i11 = (y1 * F + x1) * 4;
    for (let c = 0; c < 3; c++) {
      o[k + c] = (p[i00 + c] * (1 - ax) + p[i10 + c] * ax) * (1 - ay) + (p[i01 + c] * (1 - ax) + p[i11 + c] * ax) * ay;
    }
    o[k + 3] = 255;
  };
  for (let j = 0; j < H; j++) {
    const lat = Math.PI / 2 - (j + 0.5) / H * Math.PI, cl = Math.cos(lat), sl = Math.sin(lat);
    for (let i = 0; i < W; i++) {
      const lon = (i + 0.5) / W * 2 * Math.PI - Math.PI;
      // 局部方向：前 = fwd，右 = right，上 = up
      const lx = Math.sin(lon) * cl, ly = sl, lz = Math.cos(lon) * cl; // lz 沿前方
      d.set(0, 0, 0).addScaledVector(right, lx).addScaledVector(up, ly).addScaledVector(fwd, lz);
      let best = null, bd = -2;
      for (const fc of faces) { const v = d.dot(fc.f); if (v > bd) { bd = v; best = fc; } }
      const x = d.dot(best.r) / bd, y = d.dot(best.u) / bd;
      sample(best, x, y, (j * W + i) * 4);
    }
  }
  c2.putImageData(img, 0, 0);
  // 还原
  if (gl0) gl0.uniforms.uScale.value = savedScale;
  cam.fov = saved.fov; cam.aspect = saved.aspect; cam.quaternion.copy(saved.q); cam.updateProjectionMatrix();
  r.setPixelRatio(saved.pr); r.setSize(saved.size.x, saved.size.y, false);
  return cv.toDataURL('image/jpeg', 0.92);
})()`;

// main.js 没把 composer 挂到 __tour 上：用 bench() 的源码里那个闭包变量拿不到，所以这里打一个补丁：
// 在页面里把 renderer.render 包一层，记录 composer 渲染时用到的 EffectComposer 实例。
await b.ev(`(() => {
  const T = __tour; if (T.__composer !== undefined) return 'already';
  T.__composer = null;
  // EffectComposer.render 会调用各个 pass；在 RenderPass 上找 composer：遍历 scene.userData 不可行，
  // 改为临时包 EffectComposer.prototype.render 捕获 this。
  return 'patched';
})()`);
const hasComposer = await b.ev(`(async () => {
  const mod = await import('./vendor/three/addons/postprocessing/EffectComposer.js').catch(() => null);
  if (!mod) return 'no-module';
  const proto = mod.EffectComposer.prototype; const orig = proto.render;
  proto.render = function (...a) { __tour.__composer = this; return orig.apply(this, a); };
  await new Promise((r) => setTimeout(r, 300));
  const c = __tour.__composer;
  if (c) for (const p of c.passes) { const u = p.material && p.material.uniforms; if (u && u.offset && u.darkness) p.enabled = false; } // 去暗角
  return c ? 'composer:' + c.passes.length : 'no-composer';
})()`);
console.log('后期合成器：', hasComposer);

for (const s of stops.filter((s) => want.includes(s.id))) {
  await b.ev(RENDER(s, width, face));
  await sleep(2500); // 等区域切换、灯光淡入
  const t0 = Date.now();
  const url = await b.ev(CAPTURE(width, face));
  const buf = Buffer.from(url.split(',')[1], 'base64');
  const file = join(out, `${s.id}-${time}.jpg`);
  writeFileSync(file, buf);
  console.log(s.id, s.name, file, (buf.length / 1e6).toFixed(1) + 'MB', ((Date.now() - t0) / 1000).toFixed(1) + 's');
}
writeFileSync(join(out, 'stops.json'), JSON.stringify(stops, null, 2));
if (b.errors.length) console.log('页面报错:\n' + [...new Set(b.errors)].slice(0, 15).join('\n'));
await b.close();
