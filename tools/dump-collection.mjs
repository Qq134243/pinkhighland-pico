// 从网页版导出“藏馆手册”的藏品清单（和网页里的 companion.collection() 完全一致）
import { writeFileSync } from 'node:fs';
import { join } from 'node:path';
const WEB = process.env.MANOR_WEB || process.env.HOME + '/haochen/Pink Highland云参观';
const { launch, sleep } = await import(join(WEB, 'tools/cdp.mjs'));
const b = await launch({ port: 9500 + Math.floor(Math.random() * 300), width: 1280, height: 720 });
await b.goto('http://localhost:8090/?q=low');
await b.waitFor('window.__tour && window.__tour.ready', 300000, 'ready');
await sleep(500);
const json = await b.ev(`JSON.stringify(__tour.companion.collection().map(e => ({
  key: e.key, type: e.type, zone: e.zone, floor: e.floor, title: e.title, short: e.short, en: e.en, kind: e.kind,
  text: e.text, img: e.img, by: e.d.by || null, year: e.d.year || null, at: e.d.at || null, medium: e.d.medium || null,
  sceneName: e.scene ? (e.scene.name || null) : null, hasScene: !!e.scene,
})))`);
writeFileSync(process.argv[2] || 'data/collection-raw.json', JSON.stringify(JSON.parse(json), null, 1));
console.log(JSON.parse(json).length, 'items');
if (b.errors.length) console.log([...new Set(b.errors)].slice(0, 5).join('\n'));
await b.close();
