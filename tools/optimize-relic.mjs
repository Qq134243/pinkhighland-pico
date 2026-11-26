// 把 Tripo 生成的高精模型（约 10 万面、4K PBR）压成头显用的两档：
//   models/<id>.glb      体积窗口「拿在手里看」：≤ 60k 面，贴图 2048
//   models-lite/<id>.glb 沉浸模式面前那一圈：≤ 16k 面，贴图 1024
// 只用 PICO 引擎能读的普通 glTF（不用 meshopt / 量化 / WebP 扩展）。
// 用法：node tools/optimize-relic.mjs <输入目录> <assets 目录> <id ...>
import { createRequire } from 'node:module';
import { mkdirSync, statSync } from 'node:fs';
import { join } from 'node:path';

const WEB = process.env.MANOR_WEB || process.env.HOME + '/haochen/Pink Highland云参观';
const require = createRequire(join(WEB, 'tools/package.json'));
const { NodeIO } = require('@gltf-transform/core');
const { ALL_EXTENSIONS } = require('@gltf-transform/extensions');
const { weld, simplify, dedup, prune, textureCompress } = require('@gltf-transform/functions');
const { MeshoptSimplifier } = require('meshoptimizer');
const sharp = require('sharp');

const [inDir, assets, ...ids] = process.argv.slice(2);
await MeshoptSimplifier.ready;
const io = new NodeIO().registerExtensions(ALL_EXTENSIONS);

const TIERS = [
  { dir: 'models', tris: 60000, tex: 2048, error: 0.003 },
  { dir: 'models-lite', tris: 16000, tex: 1024, error: 0.03 },
];

const triCount = (doc) => {
  let t = 0;
  for (const m of doc.getRoot().listMeshes()) for (const p of m.listPrimitives()) { const i = p.getIndices(); t += (i ? i.getCount() : p.getAttribute('POSITION').getCount()) / 3; }
  return Math.round(t);
};

for (const id of ids) {
  for (const tier of TIERS) {
    const doc = await io.read(join(inDir, `${id}.glb`));
    const before = triCount(doc);
    await doc.transform(weld());
    if (before > tier.tris) {
      await doc.transform(simplify({ simplifier: MeshoptSimplifier, ratio: tier.tris / before, error: tier.error, lockBorder: false }));
    }
    // 法线贴图保持 PNG（无损），其它转 JPEG；统一缩到 tier.tex
    const normals = new Set(doc.getRoot().listMaterials().map((m) => m.getNormalTexture()).filter(Boolean));
    for (const tex of doc.getRoot().listTextures()) {
      const img = Buffer.from(tex.getImage());
      const s = sharp(img).resize(tier.tex, tier.tex, { fit: 'inside', withoutEnlargement: true });
      const isNormal = normals.has(tex);
      const buf = isNormal ? await s.png({ compressionLevel: 9 }).toBuffer() : await s.jpeg({ quality: 90 }).toBuffer();
      tex.setImage(new Uint8Array(buf)).setMimeType(isNormal ? 'image/png' : 'image/jpeg');
    }
    await doc.transform(dedup(), prune());
    const outDir = join(assets, tier.dir); mkdirSync(outDir, { recursive: true });
    const dst = join(outDir, `${id}.glb`);
    await io.write(dst, doc);
    console.log(id.padEnd(28), tier.dir.padEnd(12), `${before} → ${triCount(doc)} tris`, (statSync(dst).size / 1e6).toFixed(1) + 'MB');
  }
}
