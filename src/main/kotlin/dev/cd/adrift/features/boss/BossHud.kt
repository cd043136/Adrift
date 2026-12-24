package dev.cd.adrift.features.boss

import dev.cd.adrift.features.Category
import dev.cd.adrift.features.Module
import dev.cd.adrift.features.boss.BossHudText.Part
import dev.cd.adrift.utils.SlayerUtils
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand

object BossHud : Module(
    "HUD",
    Category.BOSS,
    "Shows your boss's timer and nametag on screen.",
    // Same key as the switch hud() used to make, so it keeps its setting
    toggle = "Boss HUD",
    enabledByDefault = true,
) {
    private const val LINE_HEIGHT = 10
    private const val BOSS_LABEL = "SLAYER BOSS"

    private val exampleTimer = Component.literal("§c02:41 §5§lMANIA §b14.8s §6§lTWINCLAWS §b1.6s")
    private val exampleName = Component.literal("§4☠ §cBloodfiend V §a2,356§c❤")

    // used to size the HUD
    private val timerReferences = listOf(
        exampleTimer,
        Component.literal("§c02:41 §d§lSPECTRAL §b0.9s"),
        Component.literal("§c02:41 §4§lRESURRECT §b3.4s"),
        Component.literal("§c02:41 §9§lIMPEL §b3.0s"),
        Component.literal("§c02:41 §e§lKILLER SPRING §b14.2s"),
    )
    private val placeholder = Component.literal("§7Boss HUD (every element is hidden)")

    private val hideVanillaNametag by bool(
        "Hide Vanilla Nametag", false, "Hides the floating name, timer and label above your boss so only the Boss HUD is shown.",
    )
    private val showTimer by bool("Show Timer", true, "Slayer timer, e.g. 02:41.")
    private val showMania by bool("Show Mania", true, "Mania and its countdown.")
    private val showTwinclaws by bool("Show Twinclaws", true, "Twinclaws and its countdown.")
    private val showSpectral by bool("Show Spectral", true, "Spectral and its countdown.")
    private val showResurrect by bool("Show Resurrect", true, "Resurrect and its countdown.")
    private val showImpel by bool("Show Impel", true, "Impel and its countdown.")
    private val showKillerSpring by bool("Show Killer Spring", true, "Killer Spring and its countdown.")
    private val showBossIcon by bool("Show Boss Icon", true, "Symbols in front of the boss name.")
    private val showBossName by bool("Show Boss Name", true, "Boss name and tier, e.g. Bloodfiend V.")
    private val showBossHealth by bool("Show Boss HP", true, "Boss health.")

    init {
        hud(null, "Shows the boss's timer and nametag.", 0.5f, 0.3f, title = "Boss HUD", layout = "Boss HUD") { preview ->
            val (timerLine, nameLine) = if (preview) exampleTimer to exampleName
            else {
                val boss = SlayerUtils.boss?.takeIf { it.isAlive } ?: return@hud 0 to 0
                bossStand(boss, 2)?.customName to bossStand(boss, 1)?.customName
            }

            val lines = listOfNotNull(visibleLine(timerLine, timer = true), visibleLine(nameLine, timer = false))
            if (lines.isEmpty()) {
                if (!preview) return@hud 0 to 0

                // keep something to drag in the HUD editor
                text(placeholder, 0, 0)
                return@hud width(placeholder) to LINE_HEIGHT
            }

            // Fixed width so the centre doesn't shift as the timer text changes length
            val width = maxOf(
                timerReferences.maxOf { reference -> visibleLine(reference, timer = true)?.let { width(it) } ?: 0 },
                visibleLine(exampleName, timer = false)?.let { width(it) } ?: 0,
            )
            lines.forEachIndexed { i, line -> text(line, (width - width(line)) / 2, i * LINE_HEIGHT) }
            width to LINE_HEIGHT * lines.size
        }
    }

    // +1 = nametag, +2 = timer, +3 = "SLAYER BOSS" label
    private fun bossStand(boss: Entity, offset: Int): Entity? = mc.level?.getEntity(boss.id + offset)

    private fun visibleLine(line: Component?, timer: Boolean): Component? =
        line?.let { BossHudText.filter(it, timer, ::isPartShown) }

    private fun isPartShown(part: Part): Boolean = when (part) {
        Part.TIMER -> showTimer
        Part.MANIA -> showMania
        Part.TWINCLAWS -> showTwinclaws
        Part.SPECTRAL -> showSpectral
        Part.RESURRECT -> showResurrect
        Part.IMPEL -> showImpel
        Part.KILLER_SPRING -> showKillerSpring
        Part.ICON -> showBossIcon
        Part.NAME -> showBossName
        Part.HEALTH -> showBossHealth
    }

    @JvmStatic
    fun isVanillaNametagHidden(entity: Entity): Boolean {
        if (entity !is ArmorStand || !enabled || !hideVanillaNametag) return false

        val boss = SlayerUtils.boss ?: return false
        return when (entity.id - boss.id) {
            1, 2 -> true
            3 -> entity.plainTextName.contains(BOSS_LABEL)
            else -> false
        }
    }
}
