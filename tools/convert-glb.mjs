// 把网页版压缩过的 GLB（meshopt + 量化 + WebP 贴图）转成 PICO 引擎能读的普通 glTF：
// 解压网格、反量化成 float、WebP 贴图转 JPEG（有透明的转 PNG）。只读网页项目的文件，不改原件。
// 用法：node tools/convert-glb.mjs <输出目录> [模型id ...]   （不给 id 就转全部）
import { createRequire } from 'node:module';
import { mkdirSync, readdirSync, statSync } from 'node:fs';
import { join, basename } from 'node:path';

const WEB = process.env.MANOR_WEB || process.env.HOME + '/haochen/Pink Highland云参观';
const require = createRequire(join(WEB, 'tools/package.json'));
const { NodeIO } = require('@gltf-transform/core');
const { ALL_EXTENSIONS } = require('@gltf-transform/extensions');
const { dequantize, prune, dedup } = require('@gltf-transform/functions');
const { MeshoptDecoder } = require('meshoptimizer');
const sharp = require('sharp');

const [out = 'models-out', ...ids] = process.argv.slice(2);
mkdirSync(out, { recursive: true });
await MeshoptDecoder.ready;
const io = new NodeIO().registerExtensions(ALL_EXTENSIONS).registerDependencies({ 'meshopt.decoder': MeshoptDecoder });

const src = join(WEB, 'assets/models');
const files = readdirSync(src).filter((f) => f.endsWith('.glb') && (!ids.length || ids.includes(basename(f, '.glb'))));
let total = 0;
for (const f of files) {
  const doc = await io.read(join(src, f));
  await doc.transform(dequantize());
  // 贴图：WebP → JPEG / PNG
  for (const tex of doc.getRoot().listTextures()) {
    const img = tex.getImage(); if (!img) continue;
    const meta = await sharp(Buffer.from(img)).metadata();
    const alpha = meta.hasAlpha && (await sharp(Buffer.from(img)).stats()).channels[3]?.min < 250;
    const buf = alpha ? await sharp(Buffer.from(img)).png({ compressionLevel: 9 }).toBuffer()
      : await sharp(Buffer.from(img)).jpeg({ quality: 88 }).toBuffer();
    tex.setImage(new Uint8Array(buf)).setMimeType(alpha ? 'image/png' : 'image/jpeg');
    if (tex.getURI()) tex.setURI(tex.getURI().replace(/\.webp$/i, alpha ? '.png' : '.jpg'));
  }
  // 去掉网页专用扩展
  for (const ext of doc.getRoot().listExtensionsUsed()) {
    const n = ext.extensionName;
    if (n === 'EXT_meshopt_compression' || n === 'EXT_texture_webp' || n === 'KHR_mesh_quantization') ext.dispose();
  }
  await doc.transform(dedup(), prune());
  const dst = join(out, f);
  await io.write(dst, doc);
  const sz = statSync(dst).size; total += sz;
  const used = doc.getRoot().listExtensionsUsed().map((e) => e.extensionName).join(',');
  console.log(f.padEnd(34), (statSync(join(src, f)).size / 1024).toFixed(0).padStart(6) + 'KB →', (sz / 1024).toFixed(0).padStart(6) + 'KB', used);
}
console.log('total', (total / 1e6).toFixed(1) + 'MB', files.length, 'files');
