package com.pinkhighland.manor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TitleBar
import com.pico.spatial.ui.design.ToggleableChip
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pinkhighland.manor.Ids
import com.pinkhighland.manor.data.ManorData
import com.pinkhighland.manor.data.Relic

/** 藏馆手册：33 件藏品，按楼层筛选；点开看图文，有 3D 的可以「拿在手里看」。 */
@Composable
fun HandbookWindow() {
    val ctx = LocalContext.current
    val nav = LocalSpatialNavigator.current
    val all = remember { ctx.relics() }
    var filter by remember { mutableStateOf("all") }
    val list = remember(filter) {
        when (filter) {
            "all" -> all
            "3d" -> all.filter { it.hasModel }
            else -> all.filter { it.zone == filter }
        }
    }
    var selected by remember { mutableStateOf(all.firstOrNull { it.key == Shared.currentKey } ?: all.first()) }

    Column(Modifier.fillMaxSize()) {
        TitleBar(title = { Text("藏馆手册 · Handbook") })
        Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val chips = listOf("all" to "全部") + ManorData.FLOORS.map { (k, v) -> k to v.substringBefore(" ·") } + ("3d" to "可拿在手里的 3D")
            chips.forEach { (k, label) -> ToggleableChip(label = { Text(label) }, isToggleOn = filter == k, onClick = { filter = k }) }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            // 换筛选时回到列表顶部，不停在上一个筛选的滚动位置
            val gridState = rememberLazyGridState()
            LaunchedEffect(filter) { gridState.scrollToItem(0) }
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(4),
                modifier = Modifier.width(580.dp).fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(list, key = { it.key }) { r ->
                    RelicTile(r, r.key == selected.key) { selected = r; Shared.currentKey = r.key }
                }
            }
            RelicDetail(
                selected,
                Modifier.weight(1f).fillMaxHeight(),
                onHold = { nav.openRelic(selected.key) },
                onAsk = { Shared.pendingQuestion = "讲讲《${selected.short}》"; nav.openSingle(Ids.BUTLER, selected.key) },
                onCard = { nav.openSingle(Ids.KEEPSAKE, selected.key) },
            )
        }
    }
}

@Composable
private fun RelicTile(r: Relic, on: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp))) {
            if (r.img != null) AssetImage(r.img, Modifier.fillMaxSize(), maxSide = 320)
            else ModelBadge(Modifier.fillMaxSize())
            // 可以拿在手里看的，角上标「3D」
            if (r.hasModel) Text("3D", color = Brand.Gold, fontFamily = Brand.Display, style = PicoTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Brand.Wine.copy(alpha = 0.8f)).padding(horizontal = 6.dp, vertical = 2.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            r.short, style = PicoTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (on) PicoTheme.colorScheme.labelPrimary else PicoTheme.colorScheme.labelSecondary,
        )
    }
}

/** 没有照片的 3D 器物：用香槟金的「3D」字样占位 */
@Composable
private fun ModelBadge(modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text("3D", color = Brand.Gold, fontFamily = Brand.Serif, style = PicoTheme.typography.titleMedium)
    }
}

@Composable
private fun RelicDetail(r: Relic, modifier: Modifier, onHold: () -> Unit, onAsk: () -> Unit, onCard: () -> Unit) {
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            if (r.img != null) AssetImage(r.img, Modifier.fillMaxSize(), maxSide = 1024, scale = ContentScale.Fit)
            else ModelBadge(Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(r.title, style = PicoTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(listOf(r.floor, r.kind).filter { it.isNotBlank() }.joinToString(" · "), style = PicoTheme.typography.bodySmall, color = PicoTheme.colorScheme.labelTertiary)
            ManorData.metaLine(r).takeIf { it.isNotBlank() }?.let {
                Text(it, style = PicoTheme.typography.bodySmall, color = PicoTheme.colorScheme.labelTertiary)
            }
            Spacer(Modifier.height(10.dp))
            Text(r.text, style = PicoTheme.typography.bodyMediumMultiline, color = PicoTheme.colorScheme.labelSecondary)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (r.hasModel) Button(onClick = onHold) { Text("拿在手里看") }
            Button(onClick = onAsk, colors = secondaryButtonColors()) { Text("问管家") }
            Button(onClick = onCard, colors = secondaryButtonColors()) { Text("做成纪念卡") }
        }
    }
}
