package dev.cd.adrift.utils

import com.odtheking.odin.events.RenderExtractEvent
import com.odtheking.odin.utils.Color
import com.odtheking.odin.utils.render.CustomRenderType
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.VoxelShape
import kotlin.math.sqrt

object RenderUtils {
    fun RenderExtractEvent.drawFilledQuad(
        start: Vec3,
        end: Vec3,
        width: Double,
        colour: Color,
        depth: Boolean = false
    ) {
        val dx = start.x - end.x
        val dz = start.z - end.z
        val distance = sqrt(dx * dx + dz * dz)
        if (distance <= 1.0e-12 || width <= 0.0) return

        val scale = (width / 2.0) / distance
        val px = -dz * scale
        val pz = dx * scale

        drawQuads(
            listOf(
                Vec3(start.x + px, start.y, start.z + pz),
                Vec3(start.x - px, start.y, start.z - pz),
                Vec3(end.x - px, end.y, end.z - pz),
                Vec3(end.x + px, end.y, end.z + pz),
            ),
            colour, depth
        )
    }

    /**
     * Shape-accurate block tint boxes: the block's own collision boxes at `(x, y, z)`, grown by [epsilon] so they
     * don't z-fight the block faces. Draw each with a filled box so stairs/slabs/fences hug their geometry.
     */
    fun tintBoxes(shape: VoxelShape, x: Int, y: Int, z: Int, epsilon: Double = 0.002): List<AABB> =
        shape.toAabbs().map { it.move(x.toDouble(), y.toDouble(), z.toDouble()).inflate(epsilon) }

    /** Every four [vertices] make one quad. Turn off [writeDepth] for overlapping quads on the same plane. */
    fun RenderExtractEvent.drawQuads(vertices: List<Vec3>, colour: Color, depth: Boolean = false, writeDepth: Boolean = true) {
        if (vertices.size < 4) return
        val opaque = colour.alphaFloat >= 0.999f
        val renderType = when {
            // odin's depth quads z-fight each other since 0.4.0
            depth && !writeDepth -> RenderTypes.debugQuads()
            depth && opaque -> CustomRenderType.QUADS_OPAQUE
            depth -> CustomRenderType.QUADS_TRANSLUCENT
            opaque -> CustomRenderType.QUADS_ESP
            else -> CustomRenderType.QUADS_TRANSLUCENT_ESP
        }
        val rgba = colour.rgba
        submitQuads(vertices, renderType) { rgba }
    }

    /** Like [drawQuads], but coloured per vertex and visible through walls. */
    fun RenderExtractEvent.drawGradientQuads(vertices: List<Vec3>, colourAt: (Vec3) -> Int) {
        if (vertices.size >= 4) submitQuads(vertices, CustomRenderType.QUADS_TRANSLUCENT_ESP, colourAt)
    }

    private fun RenderExtractEvent.submitQuads(vertices: List<Vec3>, renderType: RenderType, colourAt: (Vec3) -> Int) {
        val camera = Minecraft.getInstance().gameRenderer.mainCamera().position()
        val cx = camera.x
        val cy = camera.y
        val cz = camera.z

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), renderType) { pose, buffer ->
            for (v in vertices) {
                buffer.addVertex(pose, (v.x - cx).toFloat(), (v.y - cy).toFloat(), (v.z - cz).toFloat()).setColor(colourAt(v))
            }
        }
    }
}
