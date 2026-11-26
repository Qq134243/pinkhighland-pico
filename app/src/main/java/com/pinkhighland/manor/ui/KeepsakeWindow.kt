package com.pinkhighland.manor.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextArea
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.design.TitleBar
import com.pinkhighland.manor.data.Butler
import com.pinkhighland.manor.data.Keepsake
import com.pinkhighland.manor.data.ManorData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 纪念卡：云展厅的 card-v2 版式，填进藏品影像、名字、观展手记和署名，存进相册。 */
@Composable
fun KeepsakeWindow() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val all = remember { ctx.relics() }
    // 纪念卡影像位要一张图：有照片的藏品才能选（3D 器物的静像以后补）
    val choices = remember { all.filter { it.img != null } }
    var key by remember { mutableStateOf(Shared.currentKey.takeIf { k -> choices.any { it.key == k } } ?: choices.first().key) }
    val relic = choices.first { it.key == key }
    var noteIdx by remember { mutableIntStateOf(0) }
    var note by remember(key) { mutableStateOf(Butler.NOTES[noteIdx](relic.short)) }
    var name by remember { mutableStateOf("") }
    var card by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf("") }

    // 外部（手册 / 3D 窗口）换了藏品，就跟着换
    LaunchedEffect(Shared.currentKey) { if (choices.any { it.key == Shared.currentKey }) key = Shared.currentKey }
    // 输入停一下再重画，避免每敲一个字都画整张卡
    LaunchedEffect(key, note, name) {
        delay(150)
        card = withContext(Dispatchers.Default) {
            val photo = relic.img?.let { ManorData.bitmap(ctx, it, 600) }
            Keepsake.draw(ctx, relic, note, name, photo)
        }
    }

    Column(Modifier.fillMaxSize()) {
        TitleBar(title = { Text("纪念卡 · Keepsake") })
        Row(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            // 左：卡片预览
            Box(Modifier.fillMaxHeight().aspectRatio(Keepsake.W / Keepsake.H.toFloat()).clip(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                card?.let { Image(it.asImageBitmap(), contentDescription = "《${relic.short}》的纪念卡预览", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            }
            // 右：选藏品、写手记、署名、保存
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("为今天的相遇，写一页观展手记", style = PicoTheme.typography.titleMedium)
                Text("选一件藏品", style = PicoTheme.typography.labelMedium, color = PicoTheme.colorScheme.labelSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(choices, key = { it.key }) { r ->
                        Box(Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).clickable { key = r.key; Shared.currentKey = r.key }) {
                            AssetImage(r.img, Modifier.fillMaxSize(), maxSide = 200)
                        }
                    }
                }
                Text("《${relic.short}》", style = PicoTheme.typography.bodyMedium, color = Brand.Gold)
                TextArea(value = note, onValueChange = { note = it.take(100) }, modifier = Modifier.fillMaxWidth().height(150.dp), placeholder = { Text("写下这一刻的感受（100 字以内）") })
                Button(
                    onClick = { noteIdx = (noteIdx + 1) % Butler.NOTES.size; note = Butler.NOTES[noteIdx](relic.short) },
                    colors = secondaryButtonColors(),
                ) { Text("换一句手记") }
                TextField(value = name, onValueChange = { name = it.take(9) }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("署名（不填就是「一位观展者」）") })
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = {
                        val bmp = card ?: return@Button
                        scope.launch {
                            val uri = withContext(Dispatchers.IO) { Keepsake.save(ctx, bmp, relic.short) }
                            status = if (uri != null) "已存进相册：图片 / PinkHighland" else "没能存进相册，请再试一次。"
                        }
                    }, enabled = card != null) { Text("存进相册") }
                    Text(status, style = PicoTheme.typography.bodySmall, color = PicoTheme.colorScheme.labelSecondary)
                }
                Text("1200 × 1600 · 云展厅纪念卡版式", style = PicoTheme.typography.bodyTiny, color = PicoTheme.colorScheme.labelTertiary)
            }
        }
    }
}
