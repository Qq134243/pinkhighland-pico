package com.pinkhighland.manor.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore

/**
 * 纪念卡：沿用云展厅 card-v2 版式原图（1200×1600），把藏品影像、名字、手记、署名填进预留位。
 * 坐标与网页版 companion.js drawCard 一致。
 */
object Keepsake {
    const val W = 1200
    const val H = 1600

    fun draw(ctx: Context, relic: Relic, note: String, name: String, photo: Bitmap?): Bitmap {
        val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        ManorData.bitmap(ctx, "brand/card-v2.jpg", 1600)?.let { c.drawBitmap(it, null, Rect(0, 0, W, H), Paint(Paint.FILTER_BITMAP_FLAG)) }
        // 左下影像位：整张按原比例放进去，不裁切
        val s = RectF(60f, 1202f, 253f, 1431f)
        c.save(); c.clipRect(s)
        c.drawColor(Color.rgb(0x2a, 0x17, 0x1d))
        photo?.let {
            val k = minOf(s.width() / it.width, s.height() / it.height)
            val w = it.width * k; val h = it.height * k
            c.drawBitmap(it, null, RectF(s.left + (s.width() - w) / 2, s.top + (s.height() - h) / 2, s.left + (s.width() + w) / 2, s.top + (s.height() + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        c.restore()
        c.drawRect(s.left + 0.5f, s.top + 0.5f, s.right - 0.5f, s.bottom - 0.5f, Paint().apply { style = Paint.Style.STROKE; color = Color.argb(128, 226, 190, 132); strokeWidth = 1f })

        val serif = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = serif; color = Color.rgb(0xe8, 0xc7, 0x91); textSize = 26f }
        c.drawText(fit("《" + limit(relic.short, 12) + "》", gold, 380f), 556f, 1219f, gold)

        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = serif; color = Color.rgb(0xf0, 0xdf, 0xc4); textSize = 19f }
        val text = limit(note.trim(), 100).ifBlank { "与《${relic.short}》相遇，把这一刻的光，轻轻收进记忆。" }
        val rules = floatArrayOf(1255f, 1299f, 1343f, 1387f); val widths = floatArrayOf(700f, 700f, 640f, 520f)
        var line = StringBuilder(); var li = 0
        for (cp in text.codePoints().toArray()) {
            if (li >= rules.size) break
            val ch = String(Character.toChars(cp))
            if (ch == "\n" || (line.isNotEmpty() && body.measureText(line.toString() + ch) > widths[li])) {
                c.drawText(line.toString(), 300f, rules[li], body); li++
                line = StringBuilder(if (ch == "\n") "" else ch)
            } else line.append(ch)
        }
        if (line.isNotEmpty() && li < rules.size) c.drawText(line.toString(), 300f, rules[li], body)

        c.drawRect(52f, 1440f, 262f, 1472f, Paint().apply { color = Color.rgb(0x2b, 0x18, 0x1e) })
        val sign = "署名 " + limit(name.trim().ifBlank { "一位观展者" }, 9)
        val sp = Paint(gold); var size = 26f
        do { sp.textSize = size; size-- } while (sp.measureText(sign) > 198 && size > 16)
        c.drawText(sign, 55f, 1463f, sp)
        return out
    }

    /** 存到相册 Pictures/PinkHighland，返回 Uri（失败为 null） */
    fun save(ctx: Context, bmp: Bitmap, title: String): Uri? = runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "PinkHighland-${title.take(16)}-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PinkHighland")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        uri
    }.getOrNull()

    private fun limit(s: String, n: Int): String { val cps = s.codePoints().toArray(); return if (cps.size <= n) s else String(cps, 0, n) + "…" }
    private fun fit(s: String, p: Paint, max: Float): String { var t = s; while (p.measureText(t) > max && t.length > 2) t = t.dropLast(2) + "》"; return t }
}
