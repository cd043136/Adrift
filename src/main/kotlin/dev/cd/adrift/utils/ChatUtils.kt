package dev.cd.adrift.utils

import com.odtheking.odin.utils.modMessage
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component

const val CHAT_PREFIX = "§5Adrift §8»§r "

fun adriftMessage(message: Any?) = modMessage(message, CHAT_PREFIX)

fun paddedMessage(message: String) = paddedMessage(Component.literal(message))

/** Sends [message] between two lines so it stands out. */
fun paddedMessage(message: Component) {
    val rule = Component.literal(" ".repeat(64)).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.STRIKETHROUGH)
    modMessage(
        Component.literal(" \n")
            .append(rule).append("\n \n")
            .append(message)
            .append("\n \n").append(rule).append("\n "),
        ""
    )
}
