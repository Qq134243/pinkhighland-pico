package com.pinkhighland.manor.ui

import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.pinkhighland.manor.R
import com.pico.spatial.ui.platform.containers.SpatialNavigator
import com.pinkhighland.manor.Ids
import com.pinkhighland.manor.data.ManorData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 几扇窗之间共享的状态（同一个进程，Compose 快照状态跨窗口可见）。 */
object Shared {
    /** 当前在看的藏品：管家和纪念卡默认用它 */
    var currentKey by mutableStateOf("work-gem-necklace")
    /** 「拿在手里看」现在拿着哪一件 */
    var relicKey by mutableStateOf("X-A03")
    /** 是否正拿着一件（大厅窗口正中显示 3D，而不是封面） */
    var holding by mutableStateOf(false)
    /** 沉浸模式里当前所在的导览点 */
    var stopId by mutableStateOf("f1")
    /** 沉浸模式是否打开 */
    var inManor by mutableStateOf(false)
    /** 管家从别的窗口收到的问题（例如手册里点「问管家」） */
    var pendingQuestion by mutableStateOf<String?>(null)
}

/** 庄园的品牌色（来自网页版：深酒红底、香槟金字） */
object Brand {
    // design-style: fixed-figma-color 网页版纪念卡与邀请函的香槟金
    val Gold = Color(0xFFE8C791)
    // design-style: fixed-figma-color 网页版邀请函底色
    val Wine = Color(0xFF2A171D)
    /** 邀请函的古典意大利体（Cormorant Garamond，SIL OFL；中文落到系统衬线体） */
    val Serif = FontFamily(
        Font(R.font.cormorant_regular, FontWeight.Normal),
        Font(R.font.cormorant_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.cormorant_semibold, FontWeight.SemiBold),
    )
    /** 雕版罗马大写字（Cinzel，SIL OFL） */
    val Display = FontFamily(Font(R.font.cinzel_regular, FontWeight.Normal), Font(R.font.cinzel_semibold, FontWeight.SemiBold))
}

/** 拿在手里看：在大厅窗口正中显示这一件（永远同一个位置；已经拿着别的就换成这一件）。 */
@Suppress("UnusedReceiverParameter")
fun SpatialNavigator.openRelic(key: String) {
    Shared.currentKey = key
    Shared.relicKey = key
    Shared.holding = true
}

fun SpatialNavigator.openSingle(id: String, key: String? = null) {
    if (key != null) Shared.currentKey = key
    openWindowContainer(id)
}

/** 从 assets 异步解码图片（不阻塞界面） */
@Composable
fun rememberAssetBitmap(path: String?, maxSide: Int = 800): Bitmap? {
    val ctx = LocalContext.current
    val bmp by produceState<Bitmap?>(null, path, maxSide) {
        value = path?.let { p -> withContext(Dispatchers.IO) { ManorData.bitmap(ctx, p, maxSide) } }
    }
    return bmp
}

@Composable
fun AssetImage(path: String?, modifier: Modifier = Modifier, maxSide: Int = 800, scale: ContentScale = ContentScale.Crop) {
    val bmp = rememberAssetBitmap(path, maxSide)
    if (bmp != null) Image(bmp.asImageBitmap(), contentDescription = null, modifier = modifier, contentScale = scale)
    else Box(modifier)
}

fun Context.relics() = ManorData.relics(this)

/** 次要按钮：浅灰底配主标签色字（默认的浅色字在浅灰底上看不清） */
@androidx.compose.runtime.Composable
fun secondaryButtonColors() = com.pico.spatial.ui.design.ButtonDefaults.buttonColors(
    containerColor = com.pico.spatial.ui.design.PicoTheme.colorScheme.fillSecondary,
    contentColor = com.pico.spatial.ui.design.PicoTheme.colorScheme.labelPrimary,
)
