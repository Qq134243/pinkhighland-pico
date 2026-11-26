package com.pinkhighland.manor.stage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector2
import com.pico.spatial.core.math.Vector3
import com.pinkhighland.manor.data.ManorData
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 360° 全景球：等距柱状投影贴图从球里面看。
 * 贴图约定（tools/panorama.mjs 生成）：图像中心 = 站点正前方；经度向右增加；第一行是天顶。
 * 引擎里贴图 v=0 是图像最底一行，所以 UV 的 v 要翻过来。
 * Stage 坐标：右手系，-Z 是正前方，+X 向右，+Y 向上。
 */
object Panorama {
    const val RADIUS = 30f
    const val EYE = 1.62f // 与网页版相机眼高一致，地上的光圈才会落在全景的地面上

    fun sphereMesh(cols: Int = 96, rows: Int = 48): MeshResource {
        val pos = ArrayList<Vector3>((cols + 1) * (rows + 1))
        val uv = ArrayList<Vector2>((cols + 1) * (rows + 1))
        val nrm = ArrayList<Vector3>((cols + 1) * (rows + 1))
        for (j in 0..rows) {
            val v = j / rows.toFloat()
            val lat = (PI / 2 - v * PI).toFloat()
            for (i in 0..cols) {
                val u = i / cols.toFloat()
                val lon = (u * 2 * PI - PI).toFloat()
                val d = Vector3(sin(lon) * cos(lat), sin(lat), -cos(lon) * cos(lat))
                pos += Vector3(d.x * RADIUS, d.y * RADIUS, d.z * RADIUS)
                nrm += Vector3(-d.x, -d.y, -d.z) // 朝里
                uv += Vector2(u, 1f - v) // PICO 引擎贴图 v=0 在图像底部
            }
        }
        val idx = ArrayList<Int>(cols * rows * 6)
        for (j in 0 until rows) for (i in 0 until cols) {
            val a = j * (cols + 1) + i; val b = a + 1; val c = a + (cols + 1); val d = c + 1
            // 从球心往外看是逆时针
            idx += listOf(a, b, c, b, d, c)
        }
        return MeshResource.createWithMeshModel(MeshModel(pos, idx, nrm, null, uv), name = "panorama-sphere")
    }

    fun material(): UnlitMaterial = UnlitMaterial.create(BlendingMode.OPAQUE).apply {
        setCullingMode(MaterialCullingMode.NONE)
        setApplyToneMapping(false) // 全景已经是网页版色调映射后的成片
    }

    fun loadTexture(ctx: Context, path: String): TextureResource {
        val bmp = ctx.assets.open(path).use { BitmapFactory.decodeStream(it) }
        return TextureResource.create(bmp).also { bmp.recycle() }
    }

    fun sphereEntity(mesh: MeshResource, mat: UnlitMaterial) = Entity().apply {
        setName("panorama")
        components.set(TransformComponent().setPosition(Vector3(0f, EYE, 0f)))
        components.set(ModelComponent(mesh, mat))
    }

    /** 脚下的家徽圆盘：遮住全景正下方（天底）拼接处，也让人知道站在哪里。 */
    fun crestEntity(ctx: Context): Entity {
        val size = 1024
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(0x2a, 0x17, 0x1d); c.drawCircle(size / 2f, size / 2f, size / 2f - 4, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 10f; p.color = Color.rgb(0xe8, 0xc7, 0x91)
        c.drawCircle(size / 2f, size / 2f, size / 2f - 24, p)
        ManorData.bitmap(ctx, "brand/crest.webp", 900)?.let { crest ->
            val k = 0.62f * size / maxOf(crest.width, crest.height)
            val w = crest.width * k; val h = crest.height * k
            c.drawBitmap(crest, null, RectF((size - w) / 2, (size - h) / 2, (size + w) / 2, (size + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val tex = TextureResource.create(bmp)
        val mat = UnlitMaterial.create(BlendingMode.TRANSPARENT).apply { setBaseColorTexture(tex); setApplyToneMapping(false) }
        val mesh = MeshResource.createPlane(1.1f, 1.1f, 0.55f)
        return Entity().apply {
            setName("crest")
            components.set(TransformComponent().setPosition(Vector3(0f, 0.004f, 0f)).setEulerAngles(EulerAngles(-90f, 0f, 0f)))
            components.set(ModelComponent(mesh, mat))
        }
    }

    /** 一枚「走到这里」的地面光圈：香槟金双环 + 中心柔光。每枚各建一份资源（销毁时会一起释放）。 */
    fun hotspotEntity(id: String, size: Float): Entity {
        val n = 512
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(n / 2f, n / 2f, n / 2f, intArrayOf(Color.argb(170, 0xf3, 0xdc, 0xaa), Color.argb(0, 0xf3, 0xdc, 0xaa)), null, android.graphics.Shader.TileMode.CLAMP)
        }
        c.drawCircle(n / 2f, n / 2f, n / 2f, glow)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.rgb(0xe8, 0xc7, 0x91) }
        ring.strokeWidth = 44f; c.drawCircle(n / 2f, n / 2f, n / 2f - 40, ring)
        ring.strokeWidth = 14f; ring.alpha = 220; c.drawCircle(n / 2f, n / 2f, n / 2f - 110, ring)
        val tex = TextureResource.create(bmp)
        val mat = UnlitMaterial.create(BlendingMode.TRANSPARENT).apply { setBaseColorTexture(tex); setApplyToneMapping(false) }
        val mesh = MeshResource.createPlane(size, size, size / 2)
        return Entity().apply {
            setName("goto-$id")
            components.set(TransformComponent().setEulerAngles(EulerAngles(-90f, 0f, 0f)))
            components.set(ModelComponent(mesh, mat))
        }
    }

    /** 站点上方悬浮的金色菱形（八面体），隔着整个房间也看得见 */
    fun beaconEntity(size: Float): Entity {
        val h = size; val w = size * 0.55f
        val pos = listOf(Vector3(0f, h, 0f), Vector3(0f, -h, 0f), Vector3(w, 0f, 0f), Vector3(-w, 0f, 0f), Vector3(0f, 0f, w), Vector3(0f, 0f, -w))
        val tri = listOf(0, 4, 2, 0, 2, 5, 0, 5, 3, 0, 3, 4, 1, 2, 4, 1, 5, 2, 1, 3, 5, 1, 4, 3)
        // 每个三角形单独顶点，好给每面一个略有不同的金色（像切面）
        val p2 = ArrayList<Vector3>(); val col = ArrayList<com.pico.spatial.core.math.Color4>(); val idx = ArrayList<Int>()
        val tones = floatArrayOf(1f, 0.82f, 0.68f, 0.9f, 0.75f, 0.6f, 0.86f, 0.7f)
        for (f in 0 until 8) {
            val t = tones[f]
            for (k in 0 until 3) { p2 += pos[tri[f * 3 + k]]; col += com.pico.spatial.core.math.Color4(0.95f * t, 0.80f * t, 0.52f * t, 1f); idx += f * 3 + k }
        }
        val mesh = MeshResource.createWithMeshModel(MeshModel(p2, idx, null, null, null, null, col), name = "beacon")
        val mat = UnlitMaterial.create(BlendingMode.OPAQUE).apply { setCullingMode(MaterialCullingMode.NONE); setApplyToneMapping(false) }
        return Entity().apply { setName("beacon"); components.set(TransformComponent()); components.set(ModelComponent(mesh, mat)) }
    }
}
