package com.pinkhighland.manor

import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.Immersion
import com.pico.spatial.ui.foundation.dsl.Placement
import com.pico.spatial.ui.foundation.dsl.PlacementContext
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import androidx.compose.ui.unit.dp
import com.pinkhighland.manor.stage.ManorStage
import com.pinkhighland.manor.ui.ButlerWindow
import com.pinkhighland.manor.ui.GuideWindow
import com.pinkhighland.manor.ui.HallPage
import com.pinkhighland.manor.ui.HandbookWindow
import com.pinkhighland.manor.ui.KeepsakeWindow

/**
 * PinkHighland 庄园 · 空间藏馆
 *
 * 共享空间里同时摆开几扇窗：
 * - 大厅（邀请函与导览，主窗口）
 * - 藏馆手册（33 件藏品）
 * - 拿在手里看：3D 藏品出现在大厅窗口正中、浮在窗前
 * - AI 管家 / 纪念卡
 * 点「走进庄园」进入独占空间：六处 360° 全景 + 面前真 3D 藏品。
 */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer { PicoTheme { HallPage() } }

        WindowContainer(id = Ids.HANDBOOK, form = Form.Planar, defaultSize = WindowContainerSize(1120.dp, 760.dp), placement = { nextTo(Placement.Orientation.Right, Ids.HALL) }) {
            PicoTheme { HandbookWindow() }
        }

        WindowContainer(id = Ids.BUTLER, form = Form.Planar, defaultSize = WindowContainerSize(640.dp, 780.dp), placement = { nextTo(Placement.Orientation.Left, Ids.HALL) }) {
            PicoTheme { ButlerWindow() }
        }

        WindowContainer(id = Ids.KEEPSAKE, form = Form.Planar, defaultSize = WindowContainerSize(1000.dp, 780.dp), placement = { nextTo(Placement.Orientation.Right, Ids.HANDBOOK, Ids.HALL) }) {
            PicoTheme { KeepsakeWindow() }
        }

        WindowContainer(id = Ids.GUIDE, form = Form.Planar, defaultSize = WindowContainerSize(900.dp, 780.dp), placement = { nextTo(Placement.Orientation.Right, Ids.KEEPSAKE, Ids.HANDBOOK, Ids.HALL) }) {
            PicoTheme { GuideWindow() }
        }

        Stage(id = Ids.MANOR, immersion = Immersion(default = 100, min = 0, max = 100)) {
            PicoTheme { ManorStage() }
        }
    }

/** 挨着第一个已经打开的窗口摆放；都没开就交给系统 */
private fun PlacementContext.nextTo(o: Placement.Orientation, vararg anchors: String): Placement {
    for (a in anchors) containers.firstOrNull { it.id == a }?.let { return Placement.placement(it, o, 24.dp) }
    return Placement.none()
}

object Ids {
    const val HALL = "hall"
    const val HANDBOOK = "handbook"
    const val BUTLER = "butler"
    const val KEEPSAKE = "keepsake"
    const val GUIDE = "guide"
    const val MANOR = "manor"
    /** 沉浸模式时要收起 / 恢复的窗口 */
    val WINDOWS = listOf(HALL, HANDBOOK, BUTLER, KEEPSAKE, GUIDE)

    /** 跨窗口传参：藏品 key */
    const val ARG_KEY = "key"
}
