package dev.cd.adrift.features.impl.rift

import com.odtheking.odin.clickgui.settings.RenderableSetting.Companion.withDependency
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.clickgui.settings.impl.ColorSetting
import com.odtheking.odin.clickgui.settings.impl.DropdownSetting
import com.odtheking.odin.clickgui.settings.impl.NumberSetting
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.RenderExtractEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.features.Module
import com.odtheking.odin.utils.Color
import com.odtheking.odin.utils.Colors
import com.odtheking.odin.utils.render.text
import com.odtheking.odin.utils.handlers.schedule
import com.odtheking.odin.utils.renderPos
import com.odtheking.odin.utils.sendCommand
import com.odtheking.odin.utils.skyblock.Island
import com.odtheking.odin.utils.skyblock.LocationUtils
import com.odtheking.odin.utils.texture
import dev.cd.adrift.events.SlayerEvent
import dev.cd.adrift.features.impl.rift.BossHudText.Part
import dev.cd.adrift.utils.Category
//? if >=26.3
import dev.cd.adrift.utils.HUD
import dev.cd.adrift.utils.RenderUtils.drawFilledQuad
import dev.cd.adrift.utils.SlayerUtils
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents
import net.minecraft.network.chat.Component
import net.minecraft.util.ARGB
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.Vec3
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.math.sqrt

object VampireHelper : Module(
    "Vampire Helper",
    category = Category.RIFT,
    description = "T5 vampire slayer qol"
) {
    private val ichorLine by BooleanSetting(
        "Ichor Line",
        default = false,
        desc = "Draws line from boss to ichor"
    )
    private val ichorLineColour by ColorSetting(
        "Ichor Line Colour",
        default = Color("ffffff66"),
        allowAlpha = true,
        desc = "Ichor line colour"
    )
    private val otherBoss by BooleanSetting(
        "On Other Boss",
        default = false,
        desc = "Also does highlight on someone else's vampire"
    )
    private val announceSpawn by BooleanSetting(
        "Announce Spawn",
        default = false,
        desc = "Send coords when your boss spawns"
    )
    private val twinclawsAlertText = Component.literal("§6§lTWINCLAWS!")

    // defaults put it where the old fixed title was on a 1080p screen at gui scale 4
    //? if >=26.3 {
    private val twinclawsAlert by HUD("Twinclaws Alert", desc = "Alert when Twinclaws spawn", x = 0.5f, y = 0.43f, scale = 3f) { example ->
    //?} else
    //private val twinclawsAlert by HUD("Twinclaws Alert", desc = "Alert when Twinclaws spawn", x = 138, y = 99, scale = 3f) { example ->
        if (!example && twinclawsAlertUntil <= System.currentTimeMillis()) return@HUD 0 to 0

        val width = mc.font.width(twinclawsAlertText)
        // textWithBackdrop draws its box 2px past the text
        textWithBackdrop(mc.font, twinclawsAlertText, 2, 2, width, ARGB.white(255))
        width + 4 to mc.font.lineHeight + 4
    }
    private val twinclawsDelay by NumberSetting(
        "Delay",
        default = 0,
        range = 0..1000,
        increment = 10,
        desc = "Delay before the alert",
        unit = "ms"
    ).withDependency { twinclawsAlert.enabled }

    private val bossHudExampleTimer = Component.literal("§c02:41 §5§lMANIA §b14.8s §6§lTWINCLAWS §b1.6s")
    private val bossHudExampleName = Component.literal("§4☠ §cBloodfiend V §a2,356§c❤")

    // used to size the HUD
    private val bossHudTimerReferences = listOf(
        bossHudExampleTimer,
        Component.literal("§c02:41 §d§lSPECTRAL §b0.9s"),
        Component.literal("§c02:41 §4§lRESURRECT §b3.4s"),
        Component.literal("§c02:41 §9§lIMPEL §b3.0s"),
        Component.literal("§c02:41 §e§lKILLER SPRING §b14.2s")
    )
    private val bossHudPlaceholder = Component.literal("§7Boss HUD (every element is hidden)")

    private val bossHud by HUD("Boss HUD", desc = "Shows your boss's timer and nametag") { example ->
        val (timerLine, nameLine) = if (example) bossHudExampleTimer to bossHudExampleName
        else {
            val boss = SlayerUtils.boss?.takeIf { it.isAlive } ?: return@HUD 0 to 0
            bossStand(boss, 2)?.customName to bossStand(boss, 1)?.customName
        }

        val lines = listOfNotNull(visibleBossLine(timerLine, timer = true), visibleBossLine(nameLine, timer = false))
        if (lines.isEmpty()) {
            if (!example) return@HUD 0 to 0

            // keep something to drag in the HUD editor
            text(bossHudPlaceholder.visualOrderText, 0, 0, Colors.WHITE)
            return@HUD mc.font.width(bossHudPlaceholder) to BOSS_HUD_LINE_HEIGHT
        }

        // fixed width so the centre doesn't shift as the timer text changes length
        val width = maxOf(
            bossHudTimerReferences.maxOf { reference -> visibleBossLine(reference, timer = true)?.let { mc.font.width(it) } ?: 0 },
            visibleBossLine(bossHudExampleName, timer = false)?.let { mc.font.width(it) } ?: 0
        )
        lines.forEachIndexed { i, line ->
            text(line.visualOrderText, (width - mc.font.width(line)) / 2, i * BOSS_HUD_LINE_HEIGHT, Colors.WHITE)
        }
        width to BOSS_HUD_LINE_HEIGHT * lines.size
    }

    private val hideVanillaNametag by BooleanSetting(
        "Hide Vanilla Nametag",
        default = false,
        desc = "Hides the floating name, timer and label above your boss so only the Boss HUD is shown"
    ).withDependency { bossHud.enabled }

    private val bossHudElements by DropdownSetting(
        "Boss HUD Elements",
        desc = "Shows toggles for what the Boss HUD displays"
    ).withDependency { bossHud.enabled }

    private val showTimer by BooleanSetting(
        "Show Timer",
        default = true,
        desc = "Slayer timer, e.g. 02:41"
    ).withDependency { bossHud.enabled && bossHudElements }

    private val showMania by BooleanSetting(
        "Show Mania",
        default = true,
        desc = "Mania and its countdown"
    ).withDependency { bossHud.enabled && bossHudElements }

    private val showTwinclaws by BooleanSetting(
        "Show Twinclaws",
        default = true,
        desc = "Twinclaws and its countdown"
    ).withDependency { bossHud.enabled && bossHudElements }

    private val showSpectral by BooleanSetting(
        "Show Spectral",
        default = true,
        desc = "Spectral and its countdown"
    ).withDependency { bossHud.enabled && bossHudElements }

    private val showResurrect by BooleanSetting(
        "Show Resurrect",
        default = true,
        desc = "Resurrect and its countdown"
    ).withDependency { bossHud.enabled && bossHudElements }

    private val showImpel by BooleanSetting(
        "Show Impel",
        default = true,
        desc = "Impel and its countdown"
    ).withDependency { bossHud.enabled && bossHudElements }

    private val showKillerSpring by BooleanSetting(
        "Show Killer Spring",
        default = true,
        desc = "Killer Spring and its countdown"
    ).withDependency { bossHud.enabled && bossHudElements }

    private val showBossIcon by BooleanSetting(
        "Show Boss Icon",
        default = true,
        desc = "Symbols in front of the boss name"
    ).withDependency { bossHud.enabled && bossHudElements }

    private val showBossName by BooleanSetting(
        "Show Boss Name",
        default = true,
        desc = "Boss name and tier, e.g. Bloodfiend V"
    ).withDependency { bossHud.enabled && bossHudElements }

    private val showBossHealth by BooleanSetting(
        "Show Boss HP",
        default = true,
        desc = "Boss health"
    ).withDependency { bossHud.enabled && bossHudElements }

    const val ICHOR_TEXTURE = "ewogICJ0aW1lc3RhbXAiIDogMTYxNTg4ODAwMDU1MywKICAicHJvZmlsZUlkIiA6ICI5ZDIyZGRhOTVmZGI0MjFmOGZhNjAzNTI1YThkZmE4ZCIsCiAgInByb2ZpbGVOYW1lIiA6ICJTYWZlRHJpZnQ0OCIsCiAgInNpZ25hdHVyZVJlcXVpcmVkIiA6IHRydWUsCiAgInRleHR1cmVzIiA6IHsKICAgICJTS0lOIiA6IHsKICAgICAgInVybCIgOiAiaHR0cDovL3RleHR1cmVzLm1pbmVjcmFmdC5uZXQvdGV4dHVyZS9jMDM0MDkyM2E2ZGU0ODI1YTE3NjgxM2QxMzM1MDNlZmYxODZkYjA4OTZlMzJiNjcwNDkyOGMyYTJiZjY4NDIyIgogICAgfQogIH0KfQ=="
    private const val TWINCLAWS_ALERT_MS = 1500L
    private const val BOSS_HUD_LINE_HEIGHT = 10
    private const val BOSS_LABEL = "SLAYER BOSS"
    private val ichors: ConcurrentHashMap<Entity, CopyOnWriteArraySet<ArmorStand>> = ConcurrentHashMap()

    @Volatile private var wasTwinclaws = false
    @Volatile private var pendingAlertAt = 0L
    @Volatile private var twinclawsAlertUntil = 0L

    init {
        // TODO: check ichor spawn timing based on armourstand timer (ICHOR 0.1s etc)
        ClientEntityEvents.ENTITY_LOAD.register { entity, _ -> onEntityLoad(entity) }
        ClientEntityEvents.ENTITY_UNLOAD.register { entity, _ -> onEntityUnload(entity) }

        on<RenderExtractEvent> {
            if (!ichorLine || ichors.isEmpty()) return@on

            val boss = bossPriority() ?: return@on
            val chosenIchor = ichors[boss]?.takeIf { it.isNotEmpty() } ?: return@on
            val player = mc.player ?: return@on

            val bossPos = boss.renderPos
            val playerPos = player.renderPos

            val playerDx = playerPos.x - bossPos.x
            val playerDz = playerPos.z - bossPos.z
            val playerDistanceSq = playerDx * playerDx + playerDz * playerDz

            for (ichor in chosenIchor) {
                // ts happened once somehow so
                if (!ichor.isAlive) continue

                val ichorPos = ichor.renderPos
                val ichorDx = ichorPos.x - bossPos.x
                val ichorDz = ichorPos.z - bossPos.z
                val ichorDistanceSq = ichorDx * ichorDx + ichorDz * ichorDz

                if (ichorDistanceSq <= 1.0e-12) continue

                val ichorDistance = sqrt(ichorDistanceSq)
                val playerDistance = sqrt(playerDistanceSq) + 2.0
                val lineLength = maxOf(playerDistance, ichorDistance)
                val ux = ichorDx / ichorDistance
                val uz = ichorDz / ichorDistance
                val y = minOf(playerPos.y, ichorPos.y) - 0.2

                val width = when {
                    ichorDistance <= 2.0 -> 0.9
                    ichorDistance >= 8.0 -> 0.3
                    else -> 0.9 - (ichorDistance - 2.0) / 6.0 * 0.6
                }
                val endA = Vec3(
                    bossPos.x + ux * lineLength,
                    y,
                    bossPos.z + uz * lineLength
                )
                val endB = Vec3(
                    bossPos.x - ux * lineLength,
                    y,
                    bossPos.z - uz * lineLength
                )

                drawFilledQuad(
                    endA,
                    endB,
                    width,
                    ichorLineColour
                )
            }
        }

        on<SlayerEvent.Spawn> {
            if (LocationUtils.currentArea != Island.Rift) return@on

            ichors.clear()
            resetTwinclawsState()
            if (!announceSpawn) return@on

            val pos = boss.blockPosition()
            sendCommand("pc x: ${pos.x}, y: ${pos.y}, z: ${pos.z} ; Boss Spawned")
        }

        on<LevelEvent.Load> { resetTwinclawsState() }
        on<LevelEvent.Unload> {
            resetTwinclawsState()
            ichors.clear()
        }

        on<TickEvent.Server> { mc.execute { pollTwinclaws() } }
    }

    private fun onEntityLoad(entity: Entity) {
        if (LocationUtils.currentArea != Island.Rift) return

        val boss = bossPriority() ?: return
        if (entity !is ArmorStand || entity.distanceTo(boss) > 6) return

        schedule(1, serverTick = true) {
            val its = entity.getItemBySlot(EquipmentSlot.HEAD)
            if (its.texture != ICHOR_TEXTURE) return@schedule

            ichors.computeIfAbsent(boss) { CopyOnWriteArraySet() }.add(entity)
        }
    }

    private fun bossPriority(): Entity? {
        return SlayerUtils.boss ?: SlayerUtils.lootshareBoss?.takeIf { otherBoss }
    }

    private fun pollTwinclaws() {
        if (!twinclawsAlert.enabled) {
            resetTwinclawsState()
            return
        }

        val boss = SlayerUtils.boss?.takeIf { it.isAlive } ?: run {
            resetTwinclawsState()
            return
        }
        val timerName = bossStand(boss, 2)?.plainTextName
        if (timerName == null || !timerName.contains("TWINCLAWS")) {
            wasTwinclaws = false
            pendingAlertAt = 0L
            return
        }

        val now = System.currentTimeMillis()
        if (!wasTwinclaws) {
            wasTwinclaws = true
            val delayMs = twinclawsDelay.toLong()
            
            if (delayMs <= 0L) {
                pendingAlertAt = 0L
                fireTwinclawsAlert()
            } 
            else pendingAlertAt = now + delayMs
            
        } else if (pendingAlertAt != 0L && now >= pendingAlertAt) {
            pendingAlertAt = 0L
            fireTwinclawsAlert()
        }
    }

    // +1 = nametag, +2 = timer, +3 = "SLAYER BOSS" label
    private fun bossStand(boss: Entity, offset: Int): Entity? = mc.level?.getEntity(boss.id + offset)

    private fun visibleBossLine(line: Component?, timer: Boolean): Component? =
        line?.let { BossHudText.filter(it, timer, ::isBossHudPartShown) }

    private fun isBossHudPartShown(part: Part): Boolean = when (part) {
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
        if (entity !is ArmorStand || !enabled || !hideVanillaNametag || !bossHud.enabled) return false

        val boss = SlayerUtils.boss ?: return false
        return when (entity.id - boss.id) {
            1, 2 -> true
            3 -> entity.plainTextName.contains(BOSS_LABEL)
            else -> false
        }
    }

    private fun fireTwinclawsAlert() {
        twinclawsAlertUntil = System.currentTimeMillis() + TWINCLAWS_ALERT_MS
    }

    private fun resetTwinclawsState() {
        wasTwinclaws = false
        pendingAlertAt = 0L
        twinclawsAlertUntil = 0L
    }

    override fun onDisable() {
        super.onDisable()
        resetTwinclawsState()
    }

    private fun onEntityUnload(entity: Entity) {
        ichors.remove(entity)
        ichors.values.forEach { it.remove(entity) }
    }
}
