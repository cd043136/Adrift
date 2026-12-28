package dev.cd.adrift.utils

//? if >=26.3 {
import com.odtheking.odin.clickgui.settings.impl.HUDSetting
import com.odtheking.odin.features.Module
import net.minecraft.client.gui.GuiGraphicsExtractor

// Odin 0.4.2 split the example out of HUD's draw block, this keeps both in one like on older versions.
// x and y are fractions of the free screen space.
fun Module.HUD(
    name: String,
    desc: String,
    x: Float = 0.01f,
    y: Float = 0.01f,
    scale: Float = 1f,
    draw: GuiGraphicsExtractor.(example: Boolean) -> Pair<Int, Int>
): HUDSetting {
    lateinit var setting: HUDSetting
    setting = HUD(name, desc, true, x, y, scale, { draw(true) }) {
        if (setting.value.width > 0) draw(false)
        else {
            // Odin only measures HUDs in its editor and misplaces them until then, so measure the example unseen
            enableScissor(0, 0, 0, 0)
            val (width, height) = draw(true)
            disableScissor()
            setting.value.measure(width, height)
        }
    }
    return setting
}
//?}
