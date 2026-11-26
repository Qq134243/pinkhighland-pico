import { createRequire } from 'node:module';
import { join } from 'node:path';
const WEB = process.env.MANOR_WEB || process.env.HOME + '/haochen/Pink Highland云参观';
const require = createRequire(join(WEB, 'tools/package.json'));
const { NodeIO } = require('@gltf-transform/core');
const { ALL_EXTENSIONS } = require('@gltf-transform/extensions');
const { MeshoptDecoder } = require('meshoptimizer');
const sharp = require('sharp');
await MeshoptDecoder.ready;
const io = new NodeIO().registerExtensions(ALL_EXTENSIONS).registerDependencies({ 'meshopt.decoder': MeshoptDecoder });
for (const f of process.argv.slice(2)) {
  const doc = await io.read(f); const root = doc.getRoot();
  let tris = 0; for (const m of root.listMeshes()) for (const p of m.listPrimitives()) { const i = p.getIndices(); tris += (i ? i.getCount() : p.getAttribute('POSITION').getCount()) / 3; }
  const tex = await Promise.all(root.listTextures().map(async (t) => { const m = await sharp(Buffer.from(t.getImage())).metadata(); return `${t.getMimeType().split('/')[1]} ${m.width}x${m.height}`; }));
  console.log(f.split('/').pop(), 'tris', Math.round(tris), 'materials', root.listMaterials().length, 'textures', tex.join(', '), 'ext', root.listExtensionsUsed().map((e) => e.extensionName).join(','));
}
