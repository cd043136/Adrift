package dev.cd.adrift.features.impl.rift

import com.odtheking.odin.clickgui.settings.impl.ColorSetting
import com.odtheking.odin.events.BlockUpdateEvent
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.RenderExtractEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.features.Module
import com.odtheking.odin.utils.Color
import com.odtheking.odin.utils.render.drawLine
import com.odtheking.odin.utils.skyblock.Island
import com.odtheking.odin.utils.skyblock.LocationUtils
import dev.cd.adrift.utils.Category
import dev.cd.adrift.utils.RenderUtils.drawGradientQuads
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.ARGB
import net.minecraft.world.InteractionResult
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

// second teleport of a frozille puts it in a 3x3x3 cube of ice, which spawns all at once
object FrozilleHelper : Module(
    "Frozille Helper",
    category = Category.RIFT,
    description = "Highlight Frozille ice cage"
) {
    private val bottomColour by ColorSetting("Bottom Colour", default = Color("ff1080a8"), allowAlpha = true, desc = "Colour at the bottom of the cage.")
    private val topColour by ColorSetting("Top Colour", default = Color("ff8200a8"), allowAlpha = true, desc = "Colour at the top of the cage.")

    private const val MIN_BLOCKS = 8
    private const val PENDING_TICKS = 3
    private const val EDGE_WIDTH = 3.5f
    private const val EDGE_WHITE = 0.45f

    private class Cage(val blocks: HashSet<BlockPos>, level: Level) {
        val original = HashSet(blocks)
        // yours, or already seen
        var revealed = false
        val bottom = blocks.minOf { it.y }
        val height = blocks.maxOf { it.y } + 1 - bottom
        // where the frozille stands, the rest of the gaps are terrain
        val hollow = BlockPos.betweenClosed(
            blocks.minOf { it.x }, bottom, blocks.minOf { it.z },
            blocks.maxOf { it.x }, bottom + height - 1, blocks.maxOf { it.z }
        ).map { it.immutable() }.filterTo(HashSet()) { it !in blocks && level.getBlockState(it).isAir }
        val box: AABB = blocks.map { AABB(it) }.reduce(AABB::minmax)
    }

    private var tick = 0
    private val pending = HashMap<BlockPos, Int>()
    private val cages = ArrayList<Cage>()
    // everything you hit in the rift, only the frozilles end up in a cage
    private val attacked = HashSet<Int>()

    init {
        on<BlockUpdateEvent> {
            if (LocationUtils.currentArea != Island.Rift) return@on
            val pos = pos.immutable()
            if (!updated.`is`(Blocks.ICE)) {
                pending -= pos
                for (cage in cages) cage.blocks -= pos
                return@on
            }

            val cage = cages.find { pos in it.original }
            if (cage != null) cage.blocks += pos // server put it back
            else if (old.isAir) pending[pos] = tick
        }

        AttackEntityCallback.EVENT.register { _, level, _, entity, _ ->
            if (enabled && level.isClientSide && LocationUtils.currentArea == Island.Rift) attacked += entity.id
            InteractionResult.PASS
        }

        on<TickEvent.End> { onTick() }
        on<LevelEvent.Load> { reset() }
        on<LevelEvent.Unload> { reset() }

        on<RenderExtractEvent> {
            for (cage in cages) if (cage.revealed) drawCage(cage)
        }
    }

    override fun onDisable() {
        super.onDisable()
        reset()
    }

    private fun reset() {
        pending.clear()
        cages.clear()
        attacked.clear()
    }

    private fun onTick() {
        tick++
        val level = mc.level ?: return reset()

        while (pending.isNotEmpty()) {
            val group = pending.keys.firstNotNullOfOrNull { pos ->
                pending.keys.filterTo(HashSet()) { isNear(pos, it) }.takeIf { it.size >= MIN_BLOCKS }
            } ?: break
            pending -= group
            cages += Cage(group, level)
        }
        pending.values.removeIf { tick - it > PENDING_TICKS }

        for (cage in cages) cage.blocks.removeIf { !level.getBlockState(it).`is`(Blocks.ICE) }
        cages.removeIf { it.blocks.isEmpty() }

        for (cage in cages) if (!cage.revealed) cage.revealed = isYours(cage, level) || isSeen(cage, level)
    }

    // the ice can spawn a few ticks before the frozille gets there
    private fun isYours(cage: Cage, level: Level): Boolean {
        val box = cage.box.inflate(0.1)
        return attacked.any { id -> level.getEntity(id)?.let { box.contains(it.position()) } == true }
    }

    private fun isSeen(cage: Cage, level: Level): Boolean {
        val player = mc.player ?: return false
        val camera = mc.gameRenderer.mainCamera()
        val eye = camera.position()
        return cage.blocks.any { pos ->
            if (!camera.cullFrustum.isVisible(AABB(pos))) return@any false
            val hit = level.clip(ClipContext(eye, Vec3.atCenterOf(pos), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player))
            hit.type == HitResult.Type.BLOCK && hit.blockPos in cage.blocks
        }
    }

    private fun isNear(a: BlockPos, b: BlockPos) = abs(a.x - b.x) <= 2 && abs(a.y - b.y) <= 2 && abs(a.z - b.z) <= 2

    private fun RenderExtractEvent.drawCage(cage: Cage) {
        val camera = mc.gameRenderer.mainCamera().position()
        // the inside only shows once the cage is broken open
        val whole = cage.blocks.size == cage.original.size
        val quads = ArrayList<Vec3>()
        val edges = HashSet<Pair<Vec3, Vec3>>()

        for (side in Direction.entries) {
            val outline = HashSet<Pair<Vec3, Vec3>>()
            for (pos in cage.blocks) {
                val neighbour = pos.relative(side)
                if (neighbour in cage.blocks || whole && neighbour in cage.hollow) continue
                val (a, b, c, d) = face(pos, side)
                // only the near side, the far side would show through and double the opacity
                if (camera.subtract(a).dot(side.unitVec3) <= 0) continue
                quads += listOf(a, b, c, d)
                // an edge between two faces on the same side is inside the shape, so it cancels out
                for (edge in listOf(a to b, d to c, a to d, b to c)) if (!outline.add(edge)) outline -= edge
            }
            edges += outline
        }

        // the gradient slowly moves up and down
        val drift = 0.12 * wave(4.0)
        val opacity = 0.93f + 0.07f * wave(2.6).toFloat()
        fun colourAt(pos: Vec3): Int {
            val height = ((pos.y - cage.bottom) / cage.height + drift).coerceIn(0.0, 1.0)
            return ARGB.srgbLerp(height.toFloat(), bottomColour.rgba, topColour.rgba)
        }
        fun edgeColourAt(pos: Vec3) = Color(ARGB.opaque(ARGB.srgbLerp(EDGE_WHITE, colourAt(pos), -1)))

        drawGradientQuads(quads) { pos ->
            val colour = colourAt(pos)
            ARGB.color((ARGB.alpha(colour) * opacity).toInt(), colour)
        }
        for ((from, to) in edges) drawLine(listOf(from, to), edgeColourAt(from), edgeColourAt(to), false, EDGE_WIDTH)
    }

    private fun face(pos: BlockPos, side: Direction): List<Vec3> {
        val positive = side.axisDirection == Direction.AxisDirection.POSITIVE
        val normal = side.unitVec3
        val origin = Vec3.atLowerCornerOf(pos).add(if (positive) normal else Vec3.ZERO)
        val (u, v) = when (side.axis) {
            Direction.Axis.X -> Vec3(0.0, 1.0, 0.0) to Vec3(0.0, 0.0, 1.0)
            Direction.Axis.Y -> Vec3(1.0, 0.0, 0.0) to Vec3(0.0, 0.0, 1.0)
            else -> Vec3(1.0, 0.0, 0.0) to Vec3(0.0, 1.0, 0.0)
        }
        return listOf(origin, origin.add(u), origin.add(u).add(v), origin.add(v))
    }

    private fun wave(seconds: Double) = sin(2 * PI * (System.nanoTime() / 1.0e9 % seconds) / seconds)
}
