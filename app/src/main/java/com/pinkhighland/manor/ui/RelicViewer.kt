package com.pinkhighland.manor.ui

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.isActive
import kotlin.coroutines.coroutineContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import com.pico.spatial.ui.design.Icon
import com.pinkhighland.manor.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import androidx.compose.foundation.layout.padding
import com.pico.spatial.ui.foundation.layout.offset
import com.pico.spatial.ui.foundation.layout.requiredDepth
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ImageBasedLightComponent
import com.pico.spatial.core.ecs.ImageBasedLightReceiverComponent
import com.pico.spatial.core.ecs.ImageBasedLightSource
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.resource.TextureResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.dsl.registerSystem
import com.pico.spatial.ui.foundation.dsl.unregisterSystem
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialScaleGesture
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pinkhighland.manor.Ids
import com.pinkhighland.manor.data.ManorData
import com.pinkhighland.manor.ecs.SpinComponent
import com.pinkhighland.manor.ecs.SpinSystem

private const val TAG = "RelicViewer"
/** 器物在模型坐标里往前挪的距离（米） */
private const val FORWARD = 0f
/** 3D 区的厚度、整体浮出窗口的距离 */
private val VIEW_DEPTH = 360.dp
private val VIEW_LIFT = 40.dp
private const val DRAG_DEG_PER_PX = 0.25f

/**
 * 「拿在手里看」：嵌在大厅窗口正中（封面图的位置），器物浮在窗口前面。
 * 永远只在这一个位置；手册里换一件，这里就换成那一件（Shared.relicKey）。
 */
@Composable
fun RelicViewer(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    // 面板在 3D 里的中心和大小：用 SpatialView 的像素尺寸经 convertPosition 换算（不猜坐标轴方向）
    var content by remember { mutableStateOf<SpatialViewContent?>(null) }
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    val depthPx = with(LocalDensity.current) { VIEW_DEPTH.toPx() }
    val frame = remember(content, sizePx) {
        val c = content ?: return@remember null
        if (sizePx.width == 0 || sizePx.height == 0) return@remember null
        val w = sizePx.width.toFloat(); val h = sizePx.height.toFloat()
        val p = { x: Float, y: Float, z: Float -> c.convertPosition(Vector3(x, y, z), ViewCoordinateSpace.Local, c.localSpatialCoordinateSpace) }
        val center = p(w / 2, h / 2, depthPx / 2)
        val a = p(0f, 0f, 0f); val bx = p(w, 0f, 0f); val by = p(0f, h, 0f)
        val wm = kotlin.math.abs(bx.x - a.x); val hm = kotlin.math.abs(by.y - a.y)
        // 往上抬一点，给底下的工具条留位置
        Vector3(center.x, center.y + hm * 0.05f, center.z) to minOf(wm, hm) * 0.58f
    }
    val center = frame?.first
    val fit = frame?.second ?: 0f
    val nav = LocalSpatialNavigator.current
    val key = Shared.relicKey
    val relic = remember(key) { ManorData.relic(ctx, key) }

    var holder by remember { mutableStateOf<Entity?>(null) }
    var model by remember { mutableStateOf<Entity?>(null) }
    var iblEntity by remember { mutableStateOf<Entity?>(null) }
    var loading by remember { mutableStateOf(true) }
    var spin by remember { mutableStateOf(true) }
    var scale by remember { mutableFloatStateOf(1f) }
    var scaling by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        SpinSystemTracker.acquire { registerSystem<SpinSystem>() }
        onDispose {
            holder?.let { if (it.valid) { it.removeFromParent(); it.destroy() } }
            holder = null; model = null
            iblEntity?.let { if (it.valid) it.destroy() }
            iblEntity = null
            SpinSystemTracker.release { unregisterSystem<SpinSystem>() }
        }
    }

    // 换藏品：拿掉旧模型，载入新模型，摆正、复位
    LaunchedEffect(key, holder, fit) {
        val h = holder ?: return@LaunchedEffect
        if (fit <= 0f) return@LaunchedEffect
        val path = relic?.model ?: return@LaunchedEffect
        loading = true
        model?.let { if (it.valid) { it.removeFromParent(); it.destroy() } }
        model = null
        val m = runCatching { Entity.loadSuspend("asset://$path") }
            .onFailure { Log.e(TAG, "load $path failed", it) }.getOrNull()
        // 载入期间已经换了别的藏品（或窗口大小变了、重新载入）：这次的结果作废，免得两件叠在一起
        if (!coroutineContext.isActive) { m?.let { if (it.valid) it.destroy() }; return@LaunchedEffect }
        // 支架上只留一件：把之前残留的全部拿掉
        h.getChildren().toList().forEach { if (it.valid) { it.removeFromParent(); it.destroy() } }
        if (m != null) {
            val b = m.getVisualBounds(m, recursive = true)
            val k = fit / (maxOf(b.size.x, b.size.y, b.size.z).takeIf { it > 1e-5f } ?: 1f)
            m.components.get<TransformComponent>()?.apply {
                setScaleVector(Vector3(k))
                // 往你这边挪 25 cm：窗口和大厅叠在一起时，器物也浮在大厅玻璃前面
                setPosition(Vector3(-b.center.x * k, -b.center.y * k, -b.center.z * k + FORWARD))
            }
            iblEntity?.let { light -> fun receive(e: Entity) { e.components.set(ImageBasedLightReceiverComponent(light)); e.getChildren().forEach(::receive) }; receive(m) }
            // 正面朝向修正：模型先居中，再整体转到正面对着你（「复位」回到的就是这个姿态）
            val pivot = Entity().apply {
                components.set(TransformComponent().setEulerAngles(EulerAngles(0f, relic.face, 0f)))
                addChild(m)
            }
            h.addChild(pivot)
            model = pivot
            // 抓取范围贴合器物本身（原来是 40cm 的固定方盒，会伸到窗口前面挡住下方工具条的点击）
            val side = maxOf(b.size.x, b.size.z) * k * 1.05f
            runCatching {
                h.components.set(CollisionComponent(collisionShape = listOf(ShapeResource.createBox(Vector3(side, b.size.y * k * 1.05f, side))), physicsMaterial = PhysicsMaterialResource()))
            }.onFailure { Log.e(TAG, "collision", it) }
        }
        scale = 1f; spin = true
        h.components.get<SpinComponent>()?.apply { reset(); enabled = true }
        h.components.get<TransformComponent>()?.apply { setQuaternion(Quat()); setScaleVector(Vector3(1f)); center?.let { setPosition(it) } }
        loading = false
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
      // 上：3D 陈列区（只占上面这块，不压住下面的工具条）
      Box(Modifier.fillMaxWidth().weight(1f)) {
        SpatialView(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { sizePx = it }
                .requiredDepth(VIEW_DEPTH)
                .offset(z = VIEW_LIFT)
                .pointerInput(Unit) {
                    detectSpatialDragGesture(
                        targetedToEntity = OnRelic,
                        context = ctx,
                        onDrag = { v ->
                            // dragAmount 是每次事件的增量（视图坐标，px）
                            if (!scaling) holder?.components?.get<SpinComponent>()?.apply {
                                yawDeg += v.dragAmount.x * DRAG_DEG_PER_PX
                                pitchDeg = (pitchDeg + v.dragAmount.y * DRAG_DEG_PER_PX).coerceIn(-80f, 80f)
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectSpatialScaleGesture(
                        targetedToEntity = OnRelic,
                        context = ctx,
                        onScaleStart = { scaling = true },
                        onScaleEnd = { scaling = false },
                        onScale = { v -> scale = (scale * v.scaleValue).coerceIn(0.4f, 2.2f) },
                    )
                },
            initial = { c, _ ->
                content = c
                // 影棚光：用沉浸模式同一张环境图照亮金属与宝石（共享空间默认的环境光偏暗）
                runCatching {
                    val ibl = withContext(Dispatchers.IO) { TextureResource.load("ibl.ktx", LoadType.FROM_ASSETS) }
                    val light = Entity().apply {
                        setName("relic-ibl")
                        ibl.use { components.set(ImageBasedLightComponent(ImageBasedLightSource.Single(it), 6f)) }
                    }
                    c.addEntity(light)
                    iblEntity = light
                }.onFailure { Log.e(TAG, "ibl", it) }
                // 模型挂在这个支架上：支架负责自转、拖动旋转、缩放；可交互（手柄射线 / 手势能抓到）
                val h = Entity().apply {
                    setName("relic-holder")
                    components.set(TransformComponent())
                    components.set(SpinComponent(enabled = spin, degPerSec = 14f))
                }
                runCatching {
                    val shape = ShapeResource.createBox(Vector3(0.05f)) // 先放一个小的，载入模型后按器物大小换掉
                    h.components.set(InteractableComponent())
                    h.components.set(CollisionComponent(collisionShape = listOf(shape), physicsMaterial = PhysicsMaterialResource()))
                }
                c.addEntity(h)
                holder = h
            },
            update = { _, _ ->
                val h = holder ?: return@SpatialView
                // 朝向由 SpinSystem 每帧按角度算；这里只管位置、大小、是否自转
                h.components.get<TransformComponent>()?.apply { setScaleVector(Vector3(scale)); center?.let { setPosition(it) } }
                h.components.get<SpinComponent>()?.enabled = spin
            },
        )

      }
      // 下：工具条（酒红底、香槟金字、带图标），在 3D 区外面，点得到
      Spacer(Modifier.height(10.dp))
      Row(
          Modifier.clip(RoundedCornerShape(36.dp)).background(Brand.Wine.copy(alpha = 0.95f)).padding(horizontal = 10.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
      ) {
          Text(
              if (loading) "正在取出…" else relic?.short ?: "藏品",
              color = Brand.Gold, fontFamily = Brand.Serif, fontSize = 20.sp,
              modifier = Modifier.padding(start = 14.dp, end = 10.dp),
          )
          ToolButton(R.drawable.ic_tool_spin, if (spin) "停止自转" else "自转", on = spin) { spin = !spin }
          ToolButton(R.drawable.ic_tool_reset, "复位") {
              scale = 1f
              holder?.components?.get<SpinComponent>()?.reset()
              holder?.components?.get<TransformComponent>()?.setScaleVector(Vector3(1f))
          }
          ToolButton(R.drawable.ic_tool_ask, "问管家") { relic?.let { Shared.pendingQuestion = "讲讲《${it.short}》" }; nav.openSingle(Ids.BUTLER, key) }
          ToolButton(R.drawable.ic_tool_back, "放回去", primary = true) { Shared.holding = false }
      }
      Spacer(Modifier.height(14.dp))
    }
}

/** 工具条按钮：图标 + 文字；primary 用实心金底 */
@Composable
private fun ToolButton(icon: Int, label: String, on: Boolean = false, primary: Boolean = false, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = when { primary -> Brand.Gold; on -> Brand.Gold.copy(alpha = 0.28f); else -> Brand.Gold.copy(alpha = 0.14f) },
            contentColor = if (primary) Brand.Wine else Brand.Gold,
        ),
        leadingIcon = { Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp)) },
    ) { Text(label, fontSize = 17.sp) }
}

/** 只有点到 / 拖到器物本身（relic-holder 下面的实体）时才算 3D 手势 */
private val OnRelic = TargetEntity.any { e ->
    var x: Entity? = e
    while (x != null && x.getName() != "relic-holder") x = x.getParent()
    x != null
}

/** 自转系统：查看器出现时注册，收起时注销 */
private object SpinSystemTracker {
    private var n = 0
    fun acquire(register: () -> Unit) { if (n++ == 0) register() }
    fun release(unregister: () -> Unit) { if (n > 0 && --n == 0) unregister() }
}
