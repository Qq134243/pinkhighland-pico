package com.pinkhighland.manor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.HorizontalDivider
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TitleBar
import com.pico.spatial.ui.design.ToggleableChip

/** 参观指南（怎么用）与致谢（每一样素材从哪里来）。 */
@Composable
fun GuideWindow() {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TitleBar(title = { Text("参观指南与致谢 · Guide & Credits") })
        Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToggleableChip(label = { Text("怎么参观") }, isToggleOn = tab == 0, onClick = { tab = 0 })
            ToggleableChip(label = { Text("素材与致谢") }, isToggleOn = tab == 1, onClick = { tab = 1 })
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 8.dp)) {
            if (tab == 0) GUIDE.forEach { (h, b) -> Item(h, b) } else CREDITS.forEach { (h, b) -> Item(h, b) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Item(head: String, body: String) {
    Text(head, style = PicoTheme.typography.titleSmall)
    Spacer(Modifier.height(4.dp))
    Text(body, style = PicoTheme.typography.bodyMediumMultiline, color = PicoTheme.colorScheme.labelSecondary)
    Spacer(Modifier.height(14.dp))
    HorizontalDivider()
    Spacer(Modifier.height(14.dp))
}

private val GUIDE = listOf(
    "操作方式" to "用手柄射线对准按钮或物体，扣扳机点选；裸手用捏合（拇指与食指相碰）点选。窗口可以抓住底部的横条拖到你喜欢的位置。",
    "大厅窗口" to "打开 App 首先看到的邀请函。从这里进入庄园，或打开藏馆手册、AI 管家、纪念卡、参观指南。几扇窗会自动排在大厅两侧，可以同时开着。",
    "走进庄园" to "从大门外的前院开始，进入全沉浸的 360° 庄园，其他窗口会自动收起。面前略低处的导览板可以：换厅室（前院、大厅、螺旋楼梯厅、长廊画廊、书房与制表室、工坊）、在同一厅室里「上一处 / 下一处」、「左转 / 右转」（整座庄园绕你转 45°，适合坐着体验）、开关音乐、离开庄园。",
    "在庄园里走动" to "地上的金色光圈和上方悬着的金色菱形，是你可以走到的位置。点它就走过去。全庄园共 31 个站点。",
    "看展台上的器物" to "厅室的主站点面前有一圈胡桃木展台，器物在台上慢慢转。点一件器物，它上方会出现介绍牌；再点一次或点「收起」关掉。",
    "拿在手里看" to "在藏馆手册里选一件角上标着「3D」的藏品，点「拿在手里看」，它会出现在大厅窗口正中、浮在窗前：单手拖动旋转，双手捏合缩放；下方可以自转、复位（回到正面）、问管家，「放回去」回到邀请函。在手册里换一件，就在同一个位置换成那一件。",
    "AI 管家" to "问一件藏品是什么、怎么看、在哪一层。管家只按馆方资料回答，不编造年代和来历；问到位置时会给出「带我去」的按钮，直接进庄园那一层。",
    "纪念卡" to "选一件藏品，写一句观展手记、署上名字，生成 1200×1600 的纪念卡，存进相册（图片 / PinkHighland）。",
)

private val CREDITS = listOf(
    "庄园场景与 360° 全景" to "PinkHighland 原创。全景由 PinkHighland 庄园云参观（Three.js 网页版，同一作者）在本机渲染：建筑、贴图、灯光均为代码生成；部分家具与陈设模型由 Lux3D 生成。",
    "9 件 3D 古董" to "手册里这 9 件的展示图由模型渲染。骑士头盔、长剑、圣杯、星盘、沙漏、怀表、圣物匣、药罐、机械天文仪：2026 年用 Tripo AI（v3.1）按描述生成的写实模型，照十八、十九世纪及更早的样式新做，不是古董原件。",
    "创始人作品与手稿" to "作品照片与 3D 件来自 PinkHighland 创始人 Helbron Cedner 的作品（作者本人授权使用）。部分 3D 件按照片生成，细节以照片为准。",
    "参照藏画（复制品）" to "芝加哥艺术博物馆、克利夫兰艺术博物馆的公共领域作品（CC0），作为参照陈列，不是本馆藏品。",
    "背景音乐" to "巴赫《G 弦上的咏叹调》、帕赫贝尔《D 大调卡农》、亨德尔《水上音乐 · 萨拉班德》：美国空军乐团 / 海军陆战队乐团的录音，美国联邦政府作品，属公有领域。",
    "字体" to "Cinzel、Cormorant Garamond，SIL Open Font License 1.1（许可文本随 App 附带）。",
    "环境光贴图" to "ibl.ktx 来自 PICO Spatial SDK 官方示例 WelcomeSpace（Apache License 2.0）。",
    "开发工具" to "PICO Spatial SDK 6.2.8、PICO CLI；开发过程使用 AI 编程助手 Claude Code。",
    "隐私" to "App 不联网、不收集任何个人信息。纪念卡只保存在你自己设备的相册里。",
)
