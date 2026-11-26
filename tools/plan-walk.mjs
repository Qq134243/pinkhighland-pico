// 规划「街景式漫游」的站点：在网页版的碰撞数据里，按 0.5 m 网格找出能站人、离墙和家具至少 0.75 m 的位置，
// 再在每个区域里用最远点采样挑出分布均匀的站点（第一个用现有的主站点），朝向对着该区域可走地面的中心。
// 用法：node tools/plan-walk.mjs [输出 json]
import { readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
const WEB = process.env.MANOR_WEB || process.env.HOME + '/haochen/Pink Highland云参观';
const { launch, sleep } = await import(join(WEB, 'tools/cdp.mjs'));
const out = process.argv[2] || 'tools/data/walk-stops.json';
const main = JSON.parse(readFileSync('tools/data/stops.json', 'utf8'));

const ZONES = {
  yard: { name: '前院', en: 'Forecourt', level: 0, n: 3, box: [-18, 2, 18, 28] },
  f1: { name: '一楼 · 大厅', en: 'Great Hall', level: 0.9, n: 7, box: [-21.4, -15.6, 11.8, -0.8] },
  stair: { name: '螺旋楼梯厅', en: 'Stair Hall', level: 0.9, n: 3, box: [12.2, -12.2, 23.4, -0.8] },
  f2: { name: '二楼 · 长廊画廊', en: 'Long Gallery', level: 7.5, n: 6, box: [-21.4, -15.6, 11.8, -0.8] },
  f3: { name: '三楼 · 书房与制表室', en: 'Library & Workshop', level: 14.1, n: 7, box: [-21.4, -15.6, 11.8, -0.8] },
  b1: { name: '地下室 · 工坊', en: 'Workshop', level: -5.1, n: 5, box: [-21.4, -15.6, 12.2, -0.8] },
};

const b = await launch({ port: 9500 + Math.floor(Math.random() * 300), width: 800, height: 600 });
await b.goto('http://localhost:8090/?q=low');
await b.waitFor('window.__tour && window.__tour.ready', 300000, 'ready');
await sleep(500);

const plan = JSON.parse(await b.ev(`(() => {
  const P = __tour.phys, Z = ${JSON.stringify(ZONES)}, MAIN = ${JSON.stringify(main)};
  const zoneAt = (x, y, z) => { if (z > -0.45 || x < -21.6 || x > 23.6) return 'yard'; if (y < -1.5 && x < 12.3) return 'b1'; if (x > 12.05) return (z < -12.4 && y < 1.6) ? 'shaft' : 'stair'; return y < 4 ? 'f1' : y < 10.8 ? 'f2' : 'f3'; };
  const res = [];
  for (const [id, zd] of Object.entries(Z)) {
    const [x0, z0, x1, z1] = zd.box, free = [];
    for (let x = x0; x <= x1; x += 0.5) for (let z = z0; z <= z1; z += 0.5) {
      const g = P.groundAt(x, z, zd.level + 0.05, 0.3, 0.3); if (g === null || Math.abs(g - zd.level) > 0.25) continue;
      if (zoneAt(x, g, z) !== id) continue;
      const [px, pz] = P.pushOut(x, z, g, 0.75); if (Math.hypot(px - x, pz - z) > 1e-3) continue;
      free.push([x, g, z]);
    }
    if (!free.length) { res.push({ id, error: 'no free cells' }); continue; }
    const cx = free.reduce((s, p) => s + p[0], 0) / free.length, cz = free.reduce((s, p) => s + p[2], 0) / free.length;
    const m = MAIN.find((s) => s.id === id);
    const picked = [m ? [m.pos[0], m.pos[1], m.pos[2]] : free[0]];
    while (picked.length < Math.min(zd.n, free.length)) {
      let best = null, bd = -1;
      for (const p of free) { const d = Math.min(...picked.map((q) => Math.hypot(p[0] - q[0], p[2] - q[2]))); if (d > bd) { bd = d; best = p; } }
      if (bd < 2.5) break; // 站点之间至少 2.5 m
      picked.push(best);
    }
    picked.forEach((p, i) => {
      const yaw = i === 0 && m ? m.yaw : Math.atan2(-(cx - p[0]), -(cz - p[2]));
      res.push({ id: i === 0 ? id : id + '-' + i, zone: id, name: zd.name, en: zd.en, pos: p, yaw: +yaw.toFixed(4), main: i === 0 });
    });
    res.push({ id: id + '#', free: free.length });
  }
  return JSON.stringify(res);
})()`));
await b.close();

const stops = plan.filter((s) => s.pos);
for (const z of Object.keys(ZONES)) {
  const info = plan.find((s) => s.id === z + '#'); const n = stops.filter((s) => s.zone === z).length;
  console.log(z.padEnd(6), 'free cells', info?.free ?? 0, '→ stops', n);
}
writeFileSync(out, JSON.stringify(stops, null, 1));
console.log('total', stops.length, '→', out);
