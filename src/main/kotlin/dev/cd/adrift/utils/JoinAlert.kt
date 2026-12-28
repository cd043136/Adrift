package dev.cd.adrift.utils

//? if >=26.3 {
import com.odtheking.odin.OdinMod.mc
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import dev.cd.adrift.Adrift
import dev.cd.adrift.features.impl.rift.AdriftClickGUI
import net.minecraft.network.Connection
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent

/** Tells how to open [Adrift.clickGUI] when joining Hypixel, until it's disabled from the message. */
object JoinAlert {
    private const val DELAY_TICKS = 5

    // stays the same when switching lobbies, so the alert is only sent once per join
    private var connection: Connection? = null
    private var ticks = 0

    init {
        on<TickEvent.End> {
            if (!onHypixel()) return@on
            val current = mc.connection?.connection ?: return@on
            if (current !== connection) {
                connection = current
                ticks = 0
            }
            if (ticks > DELAY_TICKS) return@on
            if (ticks++ == DELAY_TICKS && AdriftClickGUI.joinAlert) send()
        }
    }

    private fun send() {
        val disable = Component.literal("§c§n[disable alert]").withStyle {
            it.withClickEvent(ClickEvent.RunCommand("/adrift disablealert"))
                .withHoverEvent(HoverEvent.ShowText(Component.literal("§7Don't show this again")))
        }

        paddedMessage(Component.literal("§3Adrift §8»§r §lTo open Adrift GUI: type /ad or /adrift§r\n").append(disable))
    }
}
//?}
