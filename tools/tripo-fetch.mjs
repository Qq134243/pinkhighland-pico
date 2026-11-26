// 按任务号取回 Tripo 结果（创建成功但轮询时断网的情况，不必重新花积分）
// 用法：node tools/tripo-fetch.mjs <输出目录> <名字> <task_id>
import { readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { homedir } from 'node:os';
const KEY = readFileSync(join(homedir(), 'pinkhighland-pico/.secrets/tripo.key'), 'utf8').trim();
const [out, name, id] = process.argv.slice(2);
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
for (let i = 0; i < 400; i++) {
  let d;
  try { d = (await (await fetch(`https://openapi.tripo3d.ai/v3/tasks/${id}`, { headers: { Authorization: `Bearer ${KEY}` } })).json()).data; }
  catch { await sleep(3000); continue; }
  if (d.status === 'success') {
    const o = d.output || {};
    for (const [url, file] of [[o.model_url, `${name}.glb`], [o.rendered_image_url, `${name}-render.webp`]]) {
      if (!url) continue;
      for (let k = 0; k < 5; k++) { try { const r = await fetch(url); writeFileSync(join(out, file), Buffer.from(await r.arrayBuffer())); break; } catch { await sleep(2000); } }
    }
    console.log(name, 'success'); process.exit(0);
  }
  if (['failed', 'cancelled', 'banned', 'expired'].includes(d.status)) { console.log(name, d.status, JSON.stringify(d).slice(0, 300)); process.exit(1); }
  await sleep(3000);
}
