package com.pinkhighland.manor.stage

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ImageBasedLightSource
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.ecs.StageEnvironmentLightingComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.AnchorComponent
import com.pico.spatial.core.ecs.AnchorEntity
import com.pico.spatial.core.ecs.anchor.AnchorTarget
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.ToggleableChip
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.dsl.registerSystem
import com.pico.spatial.ui.foundation.dsl.unregisterSystem
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.closeStage
import com.pinkhighland.manor.Ids
import com.pinkhighland.manor.data.ManorData
import com.pinkhighland.manor.data.Relic
import com.pinkhighland.manor.ecs.SpinComponent
import com.pinkhighland.manor.ecs.SpinSystem
import com.pinkhighland.manor.ui.Brand
import com.pinkhighland.manor.ui.secondaryButtonColors
import com.pinkhighland.manor.ui.Shared
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "ManorStage"
private const val NAV = "nav"
private const val INFO = "info"
/** 面前一圈展台：离你多远、台面多高、每件器物最长边多长 */
private const val ARC_R = 1.45f
private const val PLINTH_H = 0.95f
private const val PLINTH_R = 0.11f
private const val ITEM = 0.24f
/** 附着面板的放大倍数（面板默认尺寸在 1 米多外偏小） */
/** 导览板：离眼睛 0.95 米、比视线低 0.3 米（约 17°），朝你仰 15° */
private const val NAV_DIST = 0.95f
private const val NAV_DROP = 0.3f
private const val NAV_TILT = 15f
private const val NAV_SCALE = 2.0f
/** 左转 / 右转一次的角度 */
private const val TURN_STEP = 45f
private const val INFO_SCALE = 1.8f

/** 走进庄园：360° 全景 + 面前一圈真 3D 藏品 + 导览板。 */
@Composable
fun ManorStage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val nav = LocalSpatialNavigator.current
    val stops = remember { ManorData.stops(ctx) }
    val relics = remember { ManorData.relics(ctx) }

    var root by remember { mutableStateOf<Entity?>(null) }
    var material by remember { mutableStateOf<UnlitMaterial?>(null) }
    var texture by remember { mutableStateOf<TextureResource?>(null) }
    val shown = remember { mutableStateListOf<Shown>() }
    val rings = remember { mutableStateListOf<Entity>() }
    var turn by remember { mutableStateOf(0f) }
    // 空间音频：一支弦乐在房间左前方演奏（声音从那个方位传来，转身时方位跟着变）
    var musicOn by remember { mutableStateOf(true) }
    var musicEntity by remember { mutableStateOf<Entity?>(null) }
    var player by remember { mutableStateOf<AudioPlayerController?>(null) }
    var track by remember { mutableStateOf<AudioResource?>(null) }
    val zones = remember { ManorData.zones(ctx) }
    var picked by remember { mutableStateOf<Shown?>(null) }
    var loading by remember { mutableStateOf(true) }

    // 庄园打开以后再收起所有窗口（在大厅里点「走进庄园」时庄园可能还没完全打开，那时收起会失败）
    LaunchedEffect(Unit) {
        repeat(2) { kotlinx.coroutines.delay(500); Ids.WINDOWS.forEach { runCatching { nav.minimizeWindowContainer(it) } } }
    }

    DisposableEffect(Unit) {
        registerSystem<SpinSystem>()
        onDispose {
            unregisterSystem<SpinSystem>()
            runCatching { player?.stop(); player?.close() }
            runCatching { track?.close() }
            root?.takeIf { it.valid }?.destroy()
            texture?.close()
            Shared.inManor = false
        }
    }

    // 换导览点：换全景贴图，换面前的藏品
    LaunchedEffect(Shared.stopId, root) {
        val r = root ?: return@LaunchedEffect
        val mat = material ?: return@LaunchedEffect
        val stop = stops.firstOrNull { it.id == Shared.stopId } ?: stops.first()
        loading = true
        turn = 0f // 新站点按它自己的朝向开始
        val tex = runCatching { withContext(Dispatchers.IO) { Panorama.loadTexture(ctx, stop.panorama()) } }
            .onFailure { Log.e(TAG, "panorama ${stop.id}", it) }.getOrNull()
        if (tex != null) { mat.setBaseColorTexture(tex); texture?.close(); texture = tex }
        // 地上的「走到这里」光圈：同一区域里的其他站点，按网页版坐标换算到当前站点的视角
        rings.forEach { if (it.valid) { it.removeFromParent(); it.destroy() } }
        rings.clear()
        stops.filter { it.zone == stop.zone && it.id != stop.id }.forEach { o ->
            val dx = o.x - stop.x; val dz = o.z - stop.z
            val cy = cos(stop.yaw); val sy = sin(stop.yaw)
            val lx = dx * cy - dz * sy          // 站点右方
            val lf = -dx * sy - dz * cy         // 站点前方
            val dist = kotlin.math.hypot(lx, lf)
            val size = (0.6f + 0.09f * dist).coerceIn(0.7f, 2.6f) // 远处的光圈画大一点，免得找不到
            val bsize = (0.08f + 0.018f * dist).coerceIn(0.1f, 0.45f)
            val ring = Entity().apply {
                setName("goto-${o.id}")
                components.set(TransformComponent().setPosition(Vector3(lx, 0.02f, -lf)))
                addChild(Panorama.hotspotEntity(o.id, size))
                addChild(Panorama.beaconEntity(bsize).apply {
                    components.get<TransformComponent>()?.setPosition(Vector3(0f, 1.25f, 0f))
                    components.set(SpinComponent(enabled = true, degPerSec = 45f))
                })
                runCatching {
                    components.set(InteractableComponent())
                    val shape = ShapeResource.createBox(Vector3(size, 1.6f, size))
                    components.set(CollisionComponent(collisionShape = listOf(shape.offsetByTranslation(Vector3(0f, 0.8f, 0f))), physicsMaterial = PhysicsMaterialResource()))
                    shape.close()
                }
            }
            r.addChild(ring); rings += ring
        }
        // 展台：只在区域的主站点摆（那是这一层的展陈位置）
        shown.forEach { if (it.display.valid) { it.display.removeFromParent(); it.display.destroy() } }
        shown.clear(); picked = null
        val here = if (stop.main) relics.filter { it.zone == stop.zone && it.hasModel } else emptyList()
        // 半圆排开：件数少就收窄，最多左右各 72°
        val span = minOf(144f, 26f * (here.size - 1))
        here.forEachIndexed { i, rel ->
            val deg = if (here.size == 1) 0f else -span / 2 + span * i / (here.size - 1)
            val a = Math.toRadians(deg.toDouble()).toFloat()
            val display = buildDisplay(rel, PlinthMaterials()) ?: return@forEachIndexed
            display.components.get<TransformComponent>()
                ?.setPosition(Vector3(ARC_R * sin(a), 0f, -ARC_R * cos(a)))
                ?.setEulerAngles(EulerAngles(0f, -deg, 0f))
            r.addChild(display)
            shown += Shown(rel, display, display.findEntity("relic-${rel.key}") ?: display, deg)
        }
        loading = false
    }

    // 每层一首曲子（公有领域录音）：大厅巴赫《G 弦上的咏叹调》、长廊帕赫贝尔《卡农》、书房亨德尔《水上音乐 · 萨拉班德》
    val zoneNow = (stops.firstOrNull { it.id == Shared.stopId } ?: stops.first()).zone
    val trackFile = when (zoneNow) { "f2" -> "music/pachelbel-canon.mp3"; "f3", "b1" -> "music/handel-water-music-sarabande.mp3"; else -> "music/bach-air.mp3" }
    LaunchedEffect(trackFile, musicEntity) {
        val e = musicEntity ?: return@LaunchedEffect
        runCatching { player?.stop(); player?.close() }; runCatching { track?.close() }
        player = null; track = null
        val res = runCatching { withContext(Dispatchers.IO) { AudioResource.load(trackFile.substringAfterLast('/'), "asset://$trackFile", LoadType.FROM_ASSETS) /* 资源路径必须以 asset:// 开头 */ } }
            .onFailure { Log.e(TAG, "music $trackFile", it) }.getOrNull() ?: return@LaunchedEffect
        val c = e.playAudio(res)
        if (c.valid) { c.setLoop(true); if (musicOn) { if (!c.isPlaying()) c.play() } else c.pause() }
        track = res; player = c
    }
    LaunchedEffect(musicOn) { player?.let { if (musicOn) { if (!it.isPlaying()) it.resume() } else it.pause() } }

    SpatialView(
        modifier = Modifier.pointerInput(Unit) {
            detectSpatialTapGesture(context = ctx, targetedToEntity = TargetEntity.any()) { v ->
                // 点到地上的光圈：走到那个站点
                var g: Entity? = v.targetEntity
                while (g != null && !g.getName().startsWith("goto-")) g = g.getParent()
                g?.getName()?.removePrefix("goto-")?.let { id -> Shared.stopId = id; return@detectSpatialTapGesture }
                // 只认点到器物本身的点击；点到别处（导览板、全景）不改变介绍牌
                var e: Entity? = v.targetEntity
                while (e != null && !e.getName().startsWith("relic-")) e = e.getParent()
                val hit = e?.let { h -> shown.firstOrNull { it.item == h } } ?: return@detectSpatialTapGesture
                picked = if (picked?.relic?.key == hit.relic.key) null else hit
                Shared.currentKey = hit.relic.key
            }
        },
        initial = { content, attachments ->
            val r = Entity().apply { setName("manor-root"); components.set(TransformComponent()) }
            // 环境光（给 3D 藏品用；全景本身是不受光照的成片）
            runCatching {
                val ibl = withContext(Dispatchers.IO) { TextureResource.load("ibl.ktx", LoadType.FROM_ASSETS) }
                ibl.use { r.components.set(StageEnvironmentLightingComponent(ImageBasedLightSource.Single(it), 7f)) }
            }.onFailure { Log.e(TAG, "ibl", it) }
            val mesh = withContext(Dispatchers.Default) { Panorama.sphereMesh() }
            val mat = Panorama.material()
            r.addChild(Panorama.sphereEntity(mesh, mat))
            r.addChild(Panorama.crestEntity(ctx))
            val m = Entity().apply {
                setName("music")
                components.set(TransformComponent().setPosition(Vector3(-1.8f, 1.5f, -2.2f)))
                components.set(ObjectAudioComponent(volume = 0.9f))
            }
            r.addChild(m)
            musicEntity = m
            content.addEntity(r)
            attachments.entity(NAV)?.let { nav ->
                // 导览板：进庄园那一刻按你头的位置放一次（坐着、站着都在面前），之后不跟着头动；
                // 放在视线略往下的地方，平视能看到、不挡全景正中
                val anchor = AnchorEntity(AnchorTarget.createCameraTarget()).apply {
                    setName("nav-anchor")
                    // ONCE：只在第一帧对准头的位置，之后留在原地
                    components.set(AnchorComponent(AnchorTarget.createCameraTarget(), AnchorComponent.TrackingMode.ONCE).apply {
                        positionOffset = Vector3(0f, -NAV_DROP, -NAV_DIST)
                        rotationOffset = Quat(Vector3(1f, 0f, 0f), Math.toRadians(-NAV_TILT.toDouble()).toFloat())
                    })
                }
                nav.components.get<TransformComponent>()?.setPosition(Vector3(0f, 0f, 0f))?.setScaleVector(Vector3(NAV_SCALE))
                anchor.addChild(nav)
                content.addEntity(anchor)
            }
            attachments.entity(INFO)?.let { info -> info.enabled = false; content.addEntity(info) }
            material = mat
            root = r
        },
        update = { _, attachments ->
            // 原地转身：转的是整座庄园（全景、光圈、展台），导览板留在原处
            root?.components?.get<TransformComponent>()?.setEulerAngles(EulerAngles(0f, turn, 0f)) // 往右转 = 世界绕你逆时针转
            // 介绍牌挂在点中的那件器物上方，转过来正对着你
            attachments.entity(INFO)?.let { info ->
                val p = picked
                info.enabled = p != null
                if (p != null) {
                    val a = Math.toRadians(p.deg.toDouble()).toFloat(); val rr = ARC_R - 0.15f
                    info.components.get<TransformComponent>()
                        ?.setPosition(Vector3(rr * sin(a), PLINTH_H + ITEM + 0.5f, -rr * cos(a)))
                        ?.setEulerAngles(EulerAngles(0f, -p.deg, 0f))
                        ?.setScaleVector(Vector3(INFO_SCALE))
                }
            }
        },
        attachments = {
            AttachmentPanel(id = NAV, size = IntSize(1560, 440)) {
                // 整块面板铺满附着区域，四行：标题 / 厅室 / 走动与转向 / 提示，不会再被裁掉
                Column(
                    Modifier.fillMaxSize().background(Brand.Wine.copy(alpha = 0.88f), RoundedCornerShape(32.dp)).padding(horizontal = 32.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    val stop = stops.firstOrNull { it.id == Shared.stopId } ?: stops.first()
                    val here = stops.filter { it.zone == stop.zone }
                    val i = here.indexOf(stop)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stop.name + if (here.size > 1) "  ·  ${i + 1} / ${here.size}" else "", color = Brand.Gold, fontFamily = Brand.Serif, fontSize = 30.sp, modifier = Modifier.weight(1f))
                        Text(if (loading) "正在点灯…" else stop.en, color = Brand.Gold.copy(alpha = 0.7f), fontFamily = Brand.Serif, fontSize = 22.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        zones.forEach { s ->
                            val on = s.zone == stop.zone
                            // 深酒红底上：未选中的用香槟金字，选中的（浅色底）用深色字
                            ToggleableChip(
                                label = { Text(s.name.substringAfter("· ").ifBlank { s.name }, color = if (on) androidx.compose.ui.graphics.Color.Black else Brand.Gold, fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.Bold else null) },
                                isToggleOn = on, onClick = { Shared.stopId = s.id },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        // 原地转身：整座庄园绕你转 45°（坐着戴头显、或在模拟器里看左右两边用）
                        Button(onClick = { turn -= TURN_STEP }, colors = stageButtonColors()) { Text("↺ 左转") }
                        Button(onClick = { turn += TURN_STEP }, colors = stageButtonColors()) { Text("右转 ↻") }
                        if (here.size > 1) {
                            Spacer(Modifier.width(4.dp))
                            Button(onClick = { Shared.stopId = here[(i - 1 + here.size) % here.size].id }, colors = stageButtonColors()) { Text("‹ 上一处") }
                            Button(onClick = { Shared.stopId = here[(i + 1) % here.size].id }, colors = stageButtonColors()) { Text("下一处 ›") }
                        }
                        Spacer(Modifier.weight(1f))
                        Button(onClick = { musicOn = !musicOn }, colors = stageButtonColors()) { Text(if (musicOn) "♪ 音乐 开" else "♪ 音乐 关") }
                        Button(onClick = { Ids.WINDOWS.forEach { nav.restoreWindowContainer(it) }; scope.launch { closeStage() } }) { Text("离开庄园", maxLines = 1, softWrap = false) }
                    }
                    Text(
                        listOfNotNull(
                            if (rings.isNotEmpty()) "点地上的金色光圈或悬着的金菱形，就走过去。" else null,
                            if (shown.isNotEmpty()) "面前的 ${shown.size} 件器物可以点选，看它的来历。" else null,
                        ).joinToString(" ").ifBlank { "转转头，看看四周。" },
                        color = Brand.Gold.copy(alpha = 0.8f), fontSize = 18.sp,
                    )
                }
            }
            AttachmentPanel(id = INFO, size = IntSize(1240, 560)) {
                picked?.relic?.let { r ->
                    Column(Modifier.fillMaxSize().background(Brand.Wine.copy(alpha = 0.92f), RoundedCornerShape(36.dp)).padding(36.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(r.title, color = Brand.Gold, fontFamily = Brand.Serif, fontSize = 40.sp, modifier = Modifier.weight(1f))
                            Button(onClick = { picked = null }, colors = secondaryButtonColors()) { Text("收起", fontSize = 22.sp) }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(listOf(r.floor, r.kind).filter { it.isNotBlank() }.joinToString(" · "), color = Brand.Gold.copy(alpha = 0.7f), fontSize = 24.sp)
                        Spacer(Modifier.height(16.dp))
                        Text(r.text, color = Brand.Gold.copy(alpha = 0.95f), fontSize = 30.sp, lineHeight = 46.sp)
                    }
                }
            }
        },
    )
}

/** 一件展品：展台根节点（不转）→ 胡桃木台身 + 黄铜台面 + 会慢慢转的器物 */
data class Shown(val relic: Relic, val display: Entity, val item: Entity, val deg: Float)

/**
 * 一个展台用到的网格和材质。每个展台各建一份：展台销毁时会一并释放它引用的资源，
 * 几个展台共用一份的话，换导览点销毁旧展台后再建新展台就会用到已释放的资源而闪退。
 */
private class PlinthMaterials {
    val wood: PhysicallyBasedMaterial = PhysicallyBasedMaterial.create().apply {
        setBaseColor(Color4(0.13f, 0.075f, 0.05f, 1f)); setRoughness(0.42f); setMetallic(0f)
    }
    val brass: PhysicallyBasedMaterial = PhysicallyBasedMaterial.create().apply {
        setBaseColor(Color4(0.82f, 0.64f, 0.36f, 1f)); setRoughness(0.28f); setMetallic(1f)
    }
    val body: MeshResource = MeshResource.createCylinder(PLINTH_H, PLINTH_R)
    val cap: MeshResource = MeshResource.createCylinder(0.024f, PLINTH_R + 0.018f)
    val foot: MeshResource = MeshResource.createCylinder(0.05f, PLINTH_R + 0.03f)
}

private suspend fun buildDisplay(r: Relic, m: PlinthMaterials): Entity? {
    val full = r.model ?: return null
    // 沉浸模式用轻量档（models-lite：≤16k 面、1K 贴图）；没有轻量档的用原档
    val lite = full.replaceFirst("models/", "models-lite/")
    val model = (runCatching { Entity.loadSuspend("asset://$lite") }.getOrNull()
        ?: runCatching { Entity.loadSuspend("asset://$full") }.onFailure { Log.e(TAG, "load $full", it) }.getOrNull()) ?: return null
    val b = model.getVisualBounds(model, recursive = true)
    val k = ITEM / (maxOf(b.size.x, b.size.y, b.size.z).takeIf { it > 1e-5f } ?: 1f)
    // 器物底面落在台面上、水平居中
    model.components.get<TransformComponent>()?.setScaleVector(Vector3(k))
        ?.setPosition(Vector3(-b.center.x * k, -b.min.y * k, -b.center.z * k))
    fun part(mesh: MeshResource, mat: PhysicallyBasedMaterial, y: Float) = Entity().apply {
        components.set(TransformComponent().setPosition(Vector3(0f, y, 0f)))
        components.set(ModelComponent(mesh, mat))
    }
    val item = Entity().apply {
        setName("relic-${r.key}")
        components.set(TransformComponent().setPosition(Vector3(0f, PLINTH_H + 0.024f, 0f)))
        components.set(SpinComponent(enabled = true, degPerSec = 10f))
        // 正面朝向修正（Tripo 模型有的正面朝 +X）
        addChild(Entity().apply { components.set(TransformComponent().setEulerAngles(EulerAngles(0f, r.face, 0f))); addChild(model) })
        runCatching {
            components.set(InteractableComponent())
            val shape = ShapeResource.createBox(Vector3(ITEM, ITEM, ITEM))
            components.set(CollisionComponent(collisionShape = listOf(shape.offsetByTranslation(Vector3(0f, ITEM / 2, 0f))), physicsMaterial = PhysicsMaterialResource()))
            shape.close()
        }
    }
    return Entity().apply {
        setName("display-${r.key}")
        components.set(TransformComponent())
        addChild(part(m.foot, m.brass, 0.025f))
        addChild(part(m.body, m.wood, PLINTH_H / 2))
        addChild(part(m.cap, m.brass, PLINTH_H + 0.012f))
        addChild(item)
    }
}

/** 导览板（深酒红底）上的按钮：淡金底、香槟金字 */
@Composable
private fun stageButtonColors() = com.pico.spatial.ui.design.ButtonDefaults.buttonColors(
    containerColor = Brand.Gold.copy(alpha = 0.16f),
    contentColor = Brand.Gold,
)
