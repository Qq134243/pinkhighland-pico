package com.pinkhighland.manor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pinkhighland.manor.Ids
import com.pinkhighland.manor.data.ManorData
import kotlinx.coroutines.launch

/** 大厅：英式邀请函 + 五个入口。 */
@Composable
fun HallPage() {
    val ctx = LocalContext.current
    val nav = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    val relics = remember { ctx.relics() }
    val with3d = remember { relics.count { it.hasModel } }
    val stops = remember { ManorData.stops(ctx) }

    // 拿在手里看：整扇大厅窗口变成陈列台，器物在窗口正中；「放回去」回到邀请函
    if (Shared.holding) {
        Box(Modifier.fillMaxSize().padding(24.dp)) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)).background(Brand.Wine))
            RelicViewer(Modifier.fillMaxSize())
        }
        return
    }

    Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        // 左：夜色庄园 + 邀请函措辞
        Box(Modifier.width(660.dp).fillMaxHeight()) {
          Box(Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp))) {
            AssetImage("brand/cover-night.jpg", Modifier.fillMaxSize(), maxSide = 1600)
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("THE HOUSE OF PINKHIGHLAND", color = Brand.Gold, fontFamily = Brand.Display, fontSize = 22.sp, letterSpacing = 4.sp)
                Spacer(Modifier.height(8.dp))
                Text("requests the pleasure of your company", color = Brand.Gold, fontFamily = Brand.Serif, fontStyle = FontStyle.Italic, fontSize = 18.sp)
                Spacer(Modifier.height(4.dp))
                Text("— An Evening at the Manor —", color = Brand.Gold, fontFamily = Brand.Serif, fontStyle = FontStyle.Italic, fontSize = 18.sp)
            }
          }
        }

        // 右：入口
        Column(Modifier.fillMaxHeight().weight(1f).padding(vertical = 16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("PinkHighland 庄园", style = PicoTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    "黄昏时分，庄园为你开门。走进六处厅室的 360° 全景、在里面走动，或者把藏品一件件请到你的房间里，拿在手里转着看。",
                    style = PicoTheme.typography.bodyMediumMultiline,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            Shared.inManor = true
                            Shared.stopId = "yard" // 从大门外的前院开始走进去
                            nav.openStage(id = Ids.MANOR, style = StageStyle.Full)
                            // 进了庄园就把所有窗口收起来，别挡在全景正中；离开庄园时恢复
                            Ids.WINDOWS.forEach { nav.minimizeWindowContainer(it) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("走进庄园 · Enter the Manor") }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Entry("藏馆手册", Modifier.weight(1f)) { nav.openSingle(Ids.HANDBOOK) }
                    Entry("AI 管家", Modifier.weight(1f)) { nav.openSingle(Ids.BUTLER) }
                    Entry("纪念卡", Modifier.weight(1f)) { nav.openSingle(Ids.KEEPSAKE) }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { nav.openSingle(Ids.GUIDE) }, colors = secondaryButtonColors()) { Text("参观指南与致谢") }
                Spacer(Modifier.width(12.dp))
                Text("第一次来？先看看怎么参观。", style = PicoTheme.typography.bodySmall, color = PicoTheme.colorScheme.labelTertiary)
            }
            Text(
                "${relics.size} 件藏品 · $with3d 件可以拿在手里看的 3D 器物 · ${stops.count { it.main }} 个厅室、${stops.size} 处可以走到的 360° 站点",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelTertiary,
                textAlign = TextAlign.Start,
            )
        }
    }
}

@Composable
private fun Entry(label: String, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = secondaryButtonColors(),
    ) { Text(label) }
}
