package com.pinkhighland.manor.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray

/** 藏馆手册里的一件藏品（数据来自网页版 content.js，由 tools/dump-collection.mjs 导出到 assets/collection.json）。 */
data class Relic(
    val key: String,
    val type: String, // work | art | object
    val zone: String, // f1 | f2 | f3
    val floor: String,
    val title: String,
    val short: String,
    val en: String,
    val kind: String,
    val text: String,
    val by: String?,
    val year: String?,
    val at: String?,
    val medium: String?,
    /** assets 里的照片路径（works/xxx.webp），没有照片为 null */
    val img: String?,
    /** assets 里的 3D 模型路径（models/xxx.glb），没有 3D 为 null */
    val model: String?,
    /** 模型的正面朝向修正（度，绕竖直轴）：Tripo 生成的模型有的正面朝 +X，要转过来正对观众 */
    val face: Float = 0f,
    /** img 是不是由 3D 模型渲染的展示图（没有实物照片的古董） */
    val imgIsRender: Boolean = false,
) {
    val hasModel get() = model != null
}

/**
 * 沉浸模式里的一个站点：一张 360° 全景。
 * zone = 所在区域（yard/f1/stair/f2/f3/b1）；main = 该区域的主站点（导览板点区域时去这里，展台也摆在这里）；
 * x/y/z/yaw 是网页版庄园里的坐标（米，x 向东、z 向南，yaw 为 three.js 相机绕 y 轴的角），用来摆地上的「去那里」光圈。
 */
data class Stop(
    val id: String, val zone: String, val name: String, val en: String,
    val x: Float, val y: Float, val z: Float, val yaw: Float, val main: Boolean,
) {
    fun panorama(time: String = "dusk") = "pano/$id-$time.jpg"
}

object ManorData {
    const val FOUNDER = "Helbron Cedner"

    val FLOORS = linkedMapOf("f1" to "一楼 · 大厅", "f2" to "二楼 · 长廊画廊", "f3" to "三楼 · 书房与制表室")

    @Volatile private var relics: List<Relic>? = null
    @Volatile private var stops: List<Stop>? = null

    fun relics(ctx: Context): List<Relic> =
        relics ?: synchronized(this) {
            relics ?: run {
                val arr = JSONArray(ctx.assets.open("collection.json").bufferedReader().use { it.readText() })
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    fun s(k: String) = if (o.isNull(k)) null else o.optString(k).ifBlank { null }
                    Relic(
                        key = o.getString("key"), type = o.getString("type"), zone = o.getString("zone"),
                        floor = o.optString("floor"), title = o.optString("title"), short = o.optString("short"),
                        en = o.optString("en"), kind = o.optString("kind"), text = o.optString("text"),
                        by = s("by"), year = s("year"), at = s("at"), medium = s("medium"),
                        img = s("img"), model = s("model"),
                        face = o.optDouble("face", 0.0).toFloat(), imgIsRender = o.optBoolean("imgIsRender", false),
                    )
                }.also { relics = it }
            }
        }

    fun relic(ctx: Context, key: String) = relics(ctx).firstOrNull { it.key == key }

    /** 每个区域的主站点（导览板上的区域按钮） */
    fun zones(ctx: Context): List<Stop> = stops(ctx).filter { it.main }

    fun stops(ctx: Context): List<Stop> =
        stops ?: synchronized(this) {
            stops ?: run {
                val arr = JSONArray(ctx.assets.open("stops.json").bufferedReader().use { it.readText() })
                List(arr.length()) { i ->
                    arr.getJSONObject(i).let { o ->
                        val p = o.getJSONArray("pos")
                        Stop(
                            o.getString("id"), o.optString("zone", o.getString("id")), o.getString("name"), o.getString("en"),
                            p.getDouble(0).toFloat(), p.getDouble(1).toFloat(), p.getDouble(2).toFloat(),
                            o.getDouble("yaw").toFloat(), o.optBoolean("main", true),
                        )
                    }
                }.also { stops = it }
            }
        }

    /** 从 assets 读图，按 maxSide 降采样（缩略图不要整张解码）。 */
    fun bitmap(ctx: Context, path: String, maxSide: Int = 1024): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        ctx.assets.open(path).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }.getOrNull()

    /** 一行资料：作者 · 年代 · 材质 · 收藏 */
    fun metaLine(r: Relic): String = listOfNotNull(
        r.by ?: if (r.type == "work") FOUNDER else null, r.year, r.medium, r.at?.let { "现藏$it" },
    ).joinToString(" · ")
}
