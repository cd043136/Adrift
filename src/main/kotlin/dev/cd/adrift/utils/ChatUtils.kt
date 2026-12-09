package dev.cd.adrift.utils

import com.odtheking.odin.utils.modMessage

const val CHAT_PREFIX = "§5Adrift §8»§r "

fun adriftMessage(message: Any?) = modMessage(message, CHAT_PREFIX)
