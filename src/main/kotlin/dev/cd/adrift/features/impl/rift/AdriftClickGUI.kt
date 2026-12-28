package dev.cd.adrift.features.impl.rift

//? if >=26.3 {
import com.mojang.blaze3d.platform.InputConstants
import com.odtheking.odin.clickgui.settings.impl.KeybindSetting
import com.odtheking.odin.clickgui.settings.impl.MapSetting
import com.odtheking.odin.features.Module
import com.odtheking.odin.features.impl.render.ClickGUIModule.PanelData
import dev.cd.adrift.Adrift
import dev.cd.adrift.utils.Category
import dev.cd.adrift.utils.paddedMessage
import com.odtheking.odin.features.Category as OdinCategory

private const val KEYBIND_DESC = "Modify Adrift ClickGUI keybind"

/** Keybind and panel positions of [Adrift.clickGUI]. Module names have to be unique across Odin and its addons. */
object AdriftClickGUI : Module(
    "Adrift ClickGUI",
    key = null, // Odin's own keybind setting has a fixed description
    category = Category.RIFT,
    description = KEYBIND_DESC
) {
    val panelData by MapSetting("Panel Data", mutableMapOf<String, PanelData>())

    init {
        registerSetting(KeybindSetting("Keybind", InputConstants.UNKNOWN, KEYBIND_DESC).onPress {
            open()
        })
    }

    // left click, turns itself off first because opening the screen saves the config
    override fun onEnable() {
        super.onEnable()
        toggle()
        open()
    }

    private fun open() = mc.setScreenAndShow(Adrift.clickGUI)
}

/** Shown in Odin's click GUI to point to [Adrift.clickGUI], has to be registered with Odin's config to show up there. */
object AdriftHint : Module(
    "=== Adrift (hover) ===",
    key = null,
    category = OdinCategory.SKYBLOCK,
    description = "To open Adrift GUI: type /ad or /adrift",
    toggled = true
) {
    // left click, stays enabled so it keeps its highlight
    override fun onDisable() {
        super.onDisable()
        paddedMessage("§3Adrift §8»§r §l$description")
        toggle()
    }
}
//?}
