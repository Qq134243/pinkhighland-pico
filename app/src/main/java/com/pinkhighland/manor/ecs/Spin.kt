package com.pinkhighland.manor.ecs

import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3

/**
 * 绕竖直轴慢慢转（展柜铜座上那种转法）。
 * 朝向每帧都由 角度 重新算出来：X(pitchDeg) · Y(yawDeg + spinDeg)——先绕自身竖轴转，再整体前后倾，倾斜后也是原地转、不晃。
 * 不在上一帧的朝向上累乘，所以不会越转越歪；把三个角度清零就一定回到正面、立直。
 */
class SpinComponent(
    var enabled: Boolean = true,
    var degPerSec: Float = 12f,
    var yawDeg: Float = 0f,
    var pitchDeg: Float = 0f,
    var spinDeg: Float = 0f,
) : Component() {
    override fun clone(): SpinComponent = SpinComponent(enabled, degPerSec, yawDeg, pitchDeg, spinDeg)
    fun reset() { yawDeg = 0f; pitchDeg = 0f; spinDeg = 0f }
}

class SpinSystem : System() {
    private val up = Vector3(0f, 1f, 0f)
    private val right = Vector3(1f, 0f, 0f)
    override fun update(context: SceneUpdateContext) {
        val dt = context.deltaTime.coerceIn(0f, 0.1f)
        context.scene.queryEntity(EntityQueryCondition.hasComponent(SpinComponent::class.java)).forEach { e ->
            val s = e.components[SpinComponent::class.java] ?: return@forEach
            val t = e.components[TransformComponent::class.java] ?: return@forEach
            if (s.enabled) s.spinDeg = (s.spinDeg + s.degPerSec * dt) % 360f
            t.quaternion = Quat(right, rad(s.pitchDeg)) * Quat(up, rad(s.yawDeg + s.spinDeg))
        }
    }
    private fun rad(d: Float) = Math.toRadians(d.toDouble()).toFloat()
}
