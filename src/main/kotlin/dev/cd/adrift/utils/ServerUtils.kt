package dev.cd.adrift.utils

import com.odtheking.odin.OdinMod.mc

fun onHypixel() = mc.player != null && mc.currentServer?.ip?.contains("hypixel", ignoreCase = true) == true
