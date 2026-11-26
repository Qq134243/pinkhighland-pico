// Tripo 3D（v3 OpenAPI）生成藏品模型。密钥读 ~/pinkhighland-pico/.secrets/tripo.key（不进仓库、不进 App）。
// 用法：node tools/tripo.mjs <jobs.json> <输出目录> [job id ...]
//   jobs.json: [{ id, kind: "text"|"image", prompt?, negative?, image?, face_limit? }]
// 每个任务：创建 → 轮询 → 成功后立刻下载 GLB 和渲染预览（下载链接 5 分钟过期）。
// 记录写在 <输出目录>/tripo-log.json（任务号、消耗、参数），方便追溯与写参赛的创作过程。
import { readFileSync, writeFileSync, existsSync, mkdirSync } from 'node:fs';
import { join, basename } from 'node:path';
import { homedir } from 'node:os';

const KEY = readFileSync(join(homedir(), 'pinkhighland-pico/.secrets/tripo.key'), 'utf8').trim();
const API = 'https://openapi.tripo3d.ai/v3';
const MODEL = process.env.TRIPO_MODEL || 'v3.1-20260211';
const [jobsFile, out = 'tripo-out', ...only] = process.argv.slice(2);
mkdirSync(out, { recursive: true });
const jobs = JSON.parse(readFileSync(jobsFile, 'utf8')).filter((j) => !only.length || only.includes(j.id));
const logFile = join(out, 'tripo-log.json');
const log = existsSync(logFile) ? JSON.parse(readFileSync(logFile, 'utf8')) : [];
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function api(path, init = {}) {
  for (let i = 0; i < 6; i++) {
    const r = await fetch(API + path, { ...init, headers: { Authorization: `Bearer ${KEY}`, ...(init.headers || {}) } });
    const j = await r.json().catch(() => ({}));
    if (r.status === 429) { await sleep(Number(r.headers.get('retry-after') || 5) * 1000); continue; }
    if (j.code !== 0) throw new Error(`${path} → HTTP ${r.status} ${JSON.stringify(j).slice(0, 400)}`);
    return j.data;
  }
  throw new Error(`${path} → 一直被限流`);
}

async function upload(file) {
  const fd = new FormData();
  const type = file.endsWith('.png') ? 'image/png' : file.endsWith('.webp') ? 'image/webp' : 'image/jpeg';
  fd.append('file', new Blob([readFileSync(file)], { type }), basename(file));
  const d = await api('/files', { method: 'POST', body: fd });
  return d.file_token;
}

async function download(url, file) {
  const r = await fetch(url); if (!r.ok) throw new Error(`下载 ${url} → ${r.status}`);
  writeFileSync(file, Buffer.from(await r.arrayBuffer()));
}

const balance = async () => (await api('/account/balance')).balance;
const before = await balance();
console.log('余额', before, '模型', MODEL);

async function run(job) {
  const common = {
    model: MODEL, texture: true, pbr: true,
    texture_quality: job.texture_quality || 'detailed',
    geometry_quality: job.geometry_quality || 'detailed',
    face_limit: job.face_limit || 100000,
    auto_size: true,
  };
  let task;
  if (job.kind === 'text') {
    task = await api('/generation/text-to-model', { method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ ...common, prompt: job.prompt, ...(job.negative ? { negative_prompt: job.negative } : {}) }) });
  } else {
    const token = await upload(job.image);
    task = await api('/generation/image-to-model', { method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ ...common, input: token, enable_image_autofix: job.autofix !== false, texture_alignment: 'original_image' }) });
  }
  const id = task.task_id || task.id;
  console.log(job.id, '任务', id);
  const t0 = Date.now();
  for (;;) {
    await sleep(3000);
    const d = await api(`/tasks/${id}`);
    if (d.status === 'success') {
      const o = d.output || {};
      const glb = join(out, `${job.id}.glb`);
      await download(o.model_url || o.pbr_model || o.model, glb);
      if (o.rendered_image_url) await download(o.rendered_image_url, join(out, `${job.id}-render.${o.rendered_image_url.includes('.png') ? 'png' : 'webp'}`)).catch(() => {});
      console.log(job.id, '完成', ((Date.now() - t0) / 1000).toFixed(0) + 's', glb);
      return { id: job.id, task: id, status: 'success', glb, params: common, kind: job.kind, prompt: job.prompt, image: job.image };
    }
    if (['failed', 'cancelled', 'banned', 'expired'].includes(d.status)) {
      console.log(job.id, '失败', d.status, JSON.stringify(d).slice(0, 300));
      return { id: job.id, task: id, status: d.status };
    }
    if ((Date.now() - t0) > 20 * 60 * 1000) return { id: job.id, task: id, status: 'timeout' };
  }
}

// H 系列并发上限 10；这里最多同时跑 4 个
const results = [];
const queue = [...jobs];
await Promise.all(Array.from({ length: Math.min(4, queue.length) }, async () => {
  while (queue.length) { const j = queue.shift(); try { results.push(await run(j)); } catch (e) { console.log(j.id, '出错', e.message); results.push({ id: j.id, status: 'error', error: e.message }); } }
}));
const after = await balance();
console.log('余额', after, '本次消耗', (before - after).toFixed(2));
log.push({ at: new Date().toISOString(), model: MODEL, spent: before - after, results });
writeFileSync(logFile, JSON.stringify(log, null, 1));
