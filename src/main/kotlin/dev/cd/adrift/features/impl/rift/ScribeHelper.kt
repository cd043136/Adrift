package dev.cd.adrift.features.impl.rift

import com.odtheking.odin.clickgui.settings.RenderableSetting.Companion.withDependency
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.clickgui.settings.impl.ColorSetting
import com.odtheking.odin.clickgui.settings.impl.NumberSetting
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.RenderExtractEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.features.Module
import com.odtheking.odin.utils.Color
import com.odtheking.odin.utils.Color.Companion.withAlpha
import com.odtheking.odin.utils.render.drawLine
import com.odtheking.odin.utils.renderPos
import com.odtheking.odin.utils.skyblock.Island
import com.odtheking.odin.utils.skyblock.LocationUtils
import com.odtheking.odin.utils.texture
import dev.cd.adrift.utils.Category
import dev.cd.adrift.utils.RenderUtils.drawQuads
import net.minecraft.client.player.RemotePlayer
import net.minecraft.util.Mth
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f
import org.joml.Vector3f
import java.util.Base64
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

// a scribe is 3 entities: invisible zombie, +1 = head stand, +2 = nametag
object ScribeHelper : Module(
    "Scribe Helper",
    category = Category.RIFT,
    description = "Highlights Scribes, whether another player is near them and when they can be killed"
) {
    private val onlyDamaged by BooleanSetting("Only When Damaged", false, desc = "Only draw the circle around Scribes that have lost health.")
    private val circleOpacity by NumberSetting("Circle Opacity", 12, 1..100, 1, desc = "Opacity of the circle. Its edge and pulse scale with it.", unit = "%")
    private val boxOpacity by NumberSetting("Box Opacity", 60, 1..100, 1, desc = "Opacity of the box around the Scribe's head.", unit = "%")
    private val clearColour by ColorSetting("Colour", default = Color("30ff50ff"), allowAlpha = false, desc = "Colour when no one is nearby and the Scribe isn't killable yet.")

    private val nearbyColour by ColorSetting("Player Nearby Colour", default = Color("ff3030ff"), allowAlpha = false, desc = "Colour when another player is within 36 blocks of the Scribe.")

    private val killableColour by ColorSetting("Killable Colour", default = Color("ffffffff"), allowAlpha = false, desc = "Colour once the beam phase is over.")
    private val shrink by BooleanSetting("Shrink To Distance", false, desc = "Shrink the circle of killable Scribes to your distance when you are inside it.")
    private val pulse by BooleanSetting("Pulse", false, desc = "Pulse the circle of killable Scribes inwards.")
    private val pulseTime by NumberSetting("Pulse Time", 2.4, 0.5..6.0, 0.1, desc = "How long a pulse takes to reach the Scribe.", unit = "s")
        .withDependency { pulse }

    private const val RADIUS = 36.0
    private const val SEGMENTS = 128
    private const val FLOOR_OFFSET = 0.08
    private const val FLOOR_SCAN = 8.0
    private const val MAX_STEP_UP = 1.25
    private const val PULSE_RINGS = 2
    private const val EDGE_ALPHA = 2.6f
    private const val PULSE_ALPHA = 3.1f
    private const val HEALTH_SYNC_TICKS = 10

    // skull on a small armor stand
    private const val HEAD_OFFSET = -1.501f + 12.75f / 16f
    private const val HEAD_SCALE = 0.75f * 1.1875f
    private const val HEAD_HALF = 4.3f / 16f
    private const val HEAD_TOP = -8.3f / 16f
    private const val HEAD_BOTTOM = 0.3f / 16f

    // indices into headCorners
    private val HEAD_FACES = listOf(
        listOf(0, 1, 3, 2), listOf(4, 5, 7, 6),
        listOf(0, 1, 5, 4), listOf(2, 3, 7, 6),
        listOf(0, 2, 6, 4), listOf(1, 3, 7, 5)
    )

    // normal, angry, hurt
    private val HEAD_TEXTURES = listOf(
        "1aa266be18d652b66de189508c7d2b7419d6991d1660be9f01efb505e54e543b",
        "485f228b5c5185ab2d733dfced8bfd9b41589091558fa24421f08c157f9dfc75",
        "da675f7898b6aeeeaff4f57127c77fa3b7dae6b4eac18b16e3d68bbeb5aab8a8"
    )

    private class Scribe(var zombie: Zombie, var head: ArmorStand, var floor: Double) {
        var beamed = false
        var damaged = false
        var killable = false
        var playerNearby = false
    }

    private val scribes = HashMap<Int, Scribe>()

    init {
        on<TickEvent.End> { onTick() }
        on<LevelEvent.Load> { scribes.clear() }
        on<LevelEvent.Unload> { scribes.clear() }

        on<RenderExtractEvent> {
            for (scribe in scribes.values) {
                val colour = when {
                    scribe.killable -> killableColour
                    scribe.playerNearby -> nearbyColour
                    else -> clearColour
                }
                if (scribe.zombie.isAlive && (scribe.damaged || !onlyDamaged)) drawCircle(scribe, colour)
                drawHead(scribe.head, colour)
            }
        }
    }

    override fun onDisable() {
        super.onDisable()
        scribes.clear()
    }

    private fun onTick() {
        val level = mc.level
        if (level == null || LocationUtils.currentArea != Island.Rift) {
            scribes.clear()
            return
        }

        // npcs don't have v4 uuids
        val players = level.players().filter {
            it is RemotePlayer && it.uuid.version() == 4 && mc.connection?.getPlayerInfo(it.uuid) != null
        }

        val seen = HashSet<Int>()
        for (head in level.entitiesForRendering()) {
            if (head !is ArmorStand || !isScribeHead(head)) continue
            val zombie = level.getEntity(head.id - 1) as? Zombie ?: continue
            if (zombie.distanceToSqr(head) > 9.0) continue

            seen += zombie.id
            val scribe = scribes.getOrPut(zombie.id) { Scribe(zombie, head, floorBelow(zombie)) }
            scribe.zombie = zombie
            scribe.head = head
            scribe.playerNearby = players.any { horizontalDistance(it.position(), zombie.position()) <= RADIUS }
            updatePhase(scribe)
        }
        scribes.keys.retainAll(seen)
    }

    private fun updatePhase(scribe: Scribe) {
        val zombie = scribe.zombie
        // health is wrong for the first few ticks
        scribe.damaged = zombie.tickCount >= HEALTH_SYNC_TICKS && zombie.health < zombie.maxHealth

        val beaming = zombie.vehicle is ArmorStand
        if (beaming) scribe.beamed = true
        scribe.killable = scribe.beamed && !beaming

        // they float up while beaming, so keep the old floor until they land
        if (beaming) return
        val floor = floorBelow(zombie)
        if (zombie.onGround() || floor <= scribe.floor + MAX_STEP_UP) scribe.floor = floor
    }

    private fun floorBelow(entity: Entity): Double {
        val pos = entity.position()
        val hit = entity.level().clip(
            ClipContext(pos.add(0.0, 0.5, 0.0), pos.add(0.0, -FLOOR_SCAN, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity)
        )
        return if (hit.type == HitResult.Type.MISS) pos.y else hit.location.y
    }

    private fun isScribeHead(stand: ArmorStand): Boolean {
        if (!stand.isSmall) return false
        val texture = stand.getItemBySlot(EquipmentSlot.HEAD).texture ?: return false
        return try {
            val decoded = String(Base64.getDecoder().decode(texture))
            HEAD_TEXTURES.any { it in decoded }
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun RenderExtractEvent.drawCircle(scribe: Scribe, colour: Color) {
        val self = mc.player?.renderPos ?: return
        val pos = scribe.zombie.renderPos
        val centre = Vec3(pos.x, scribe.floor + FLOOR_OFFSET, pos.z)
        val radius = if (scribe.killable && shrink) min(RADIUS, horizontalDistance(self, pos)) else RADIUS
        val opacity = circleOpacity / 100f

        val edge = ring(centre, radius)
        val fill = (0 until SEGMENTS step 2).flatMap { listOf(centre, edge[it], edge[it + 1], edge[it + 2]) }
        drawQuads(fill, colour.withAlpha(opacity), depth = true, writeDepth = false)
        drawLine(edge, colour.withAlpha(min(1f, opacity * EDGE_ALPHA)), true, 2f)

        if (!scribe.killable || !pulse) return
        val time = System.nanoTime() / 1.0e9 / pulseTime
        for (i in 0 until PULSE_RINGS) {
            val progress = (time + i.toDouble() / PULSE_RINGS) % 1.0
            val alpha = min(1f, opacity * PULSE_ALPHA * sin(PI * progress).toFloat())
            drawLine(ring(centre, radius * (1 - progress)), colour.withAlpha(alpha), true, 3f)
        }
    }

    private fun RenderExtractEvent.drawHead(head: ArmorStand, colour: Color) {
        val camera = mc.gameRenderer.mainCamera().position()
        val corners = headCorners(head)
        val middle = corners[0].lerp(corners[7], 0.5)

        // back faces would show through and double the opacity
        val visible = HEAD_FACES.filter { face ->
            val centre = corners[face[0]].lerp(corners[face[2]], 0.5)
            centre.subtract(middle).dot(camera.subtract(centre)) > 0
        }
        drawQuads(visible.flatten().map { corners[it] }, colour.withAlpha(boxOpacity / 100f), depth = true)
    }

    // same transforms as the vanilla armor stand renderer
    private fun headCorners(stand: ArmorStand): List<Vec3> {
        val partial = mc.deltaTracker.getGameTimeDeltaPartialTick(true)
        val pose = stand.headPose
        val matrix = Matrix4f()
            .rotateY((180f - Mth.rotLerp(partial, stand.yBodyRotO, stand.yBodyRot)) * Mth.DEG_TO_RAD)
            .scale(-1f, -1f, 1f)
            .translate(0f, HEAD_OFFSET, 0f)
            .rotateZYX(pose.z() * Mth.DEG_TO_RAD, pose.y() * Mth.DEG_TO_RAD, pose.x() * Mth.DEG_TO_RAD)
            .scale(HEAD_SCALE)
        return List(8) {
            val corner = matrix.transformPosition(
                Vector3f(
                    if (it and 1 == 0) -HEAD_HALF else HEAD_HALF,
                    if (it and 2 == 0) HEAD_TOP else HEAD_BOTTOM,
                    if (it and 4 == 0) -HEAD_HALF else HEAD_HALF
                )
            )
            stand.renderPos.add(corner.x.toDouble(), corner.y.toDouble(), corner.z.toDouble())
        }
    }

    private fun ring(centre: Vec3, radius: Double): List<Vec3> = List(SEGMENTS + 1) {
        val angle = 2 * PI * it / SEGMENTS
        centre.add(cos(angle) * radius, 0.0, sin(angle) * radius)
    }

    private fun horizontalDistance(a: Vec3, b: Vec3) = hypot(a.x - b.x, a.z - b.z)
}
