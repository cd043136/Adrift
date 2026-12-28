package dev.cd.adrift.features.impl.rift

//? if >=26.3 {
import com.mojang.blaze3d.platform.InputConstants
import com.odtheking.odin.clickgui.HudManager
import com.odtheking.odin.clickgui.settings.impl.ActionSetting
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.clickgui.settings.impl.KeybindSetting
import com.odtheking.odin.clickgui.settings.impl.MapSetting
import com.odtheking.odin.features.Module
import com.odtheking.odin.features.impl.render.ClickGUIModule.PanelData
import dev.cd.adrift.Adrift
import dev.cd.adrift.utils.Category

private const val KEYBIND_DESC = "Modify Adrift ClickGUI keybind"

/** Keybind and panel positions of [Adrift.clickGUI]. Module names have to be unique across Odin and its addons. */
object AdriftClickGUI : Module(
    "Adrift ClickGUI",
    key = null, // Odin's own keybind setting has a fixed description
    category = Category.RIFT,
    description = KEYBIND_DESC
) {
    val panelData by MapSetting("Panel Data", mutableMapOf<String, PanelData>())

    // hidden, turned off from the chat message
    private val joinAlertSetting = registerSetting(BooleanSetting("Join alert", true, "").apply { hide() })
    val joinAlert get() = joinAlertSetting.value

    init {
        registerSetting(KeybindSetting("Keybind", InputConstants.UNKNOWN, KEYBIND_DESC).onPress {
            open()
        })
        registerSetting(ActionSetting("Open HUD Editor", "Opens the HUD editor when clicked.") {
            mc.setScreenAndShow(HudManager) // same as /odin edithud
        })
    }

    // left click, turns itself off first because opening the screen saves the config
    override fun onEnable() {
        super.onEnable()
        toggle()
        open()
    }

    fun disableJoinAlert() {
        joinAlertSetting.value = false
        config?.save()
    }

    private fun open() = mc.setScreenAndShow(Adrift.clickGUI)
}

//?}
