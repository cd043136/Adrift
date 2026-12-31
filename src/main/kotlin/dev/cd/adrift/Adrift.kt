package dev.cd.adrift

import com.odtheking.odin.clickgui.ClickGUI
//? if >=26.3 {
import com.odtheking.odin.clickgui.ui.Panel
import com.odtheking.odin.features.impl.render.ClickGUIModule.PanelData
//?}
import com.odtheking.odin.config.ModuleConfig
import com.odtheking.odin.events.core.EventBus
import com.odtheking.odin.features.ModuleManager
import dev.cd.adrift.commands.adriftCommand
//? if >=26.3 {
import dev.cd.adrift.features.impl.rift.AdriftClickGUI
//?}
import dev.cd.adrift.features.impl.rift.AnnounceMania
import dev.cd.adrift.features.impl.rift.BeaconSoul
import dev.cd.adrift.features.impl.rift.BossHighlight
import dev.cd.adrift.features.impl.rift.ClotgoyleTracer
import dev.cd.adrift.features.impl.rift.CustomTwinclaws
import dev.cd.adrift.features.impl.rift.FrozilleHelper
import dev.cd.adrift.features.impl.rift.HealthWarning
import dev.cd.adrift.features.impl.rift.ManiaHelper
import dev.cd.adrift.features.impl.rift.ResurrectAlert
import dev.cd.adrift.features.impl.rift.ScribeHelper
import dev.cd.adrift.features.impl.rift.SlayerDrops
import dev.cd.adrift.features.impl.rift.SpectralLanding
import dev.cd.adrift.features.impl.rift.TwinclawsFix
import dev.cd.adrift.features.impl.rift.UpdateChecker
import dev.cd.adrift.features.impl.rift.VampireHelper
import dev.cd.adrift.features.impl.rift.VampireSplits
//? if >=26.3
import dev.cd.adrift.utils.JoinAlert
import dev.cd.adrift.utils.SlayerUtils
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback

object Adrift : ClientModInitializer {

    // Register modules by adding to the list
    private val modules = listOf(
        UpdateChecker,
        //? if >=26.3
        AdriftClickGUI,
        VampireHelper,
        HealthWarning,
        AnnounceMania,
        VampireSplits,
        SlayerDrops,
        BossHighlight,
        BeaconSoul,
        TwinclawsFix,
        ManiaHelper,
        ClotgoyleTracer,
        CustomTwinclaws,
        SpectralLanding,
        ResurrectAlert,
        ScribeHelper,
        FrozilleHelper
    )

    //? if >=26.3 {
    // Since 0.4.2 Odin's click GUI only shows Odin's own modules
    val clickGUI by lazy {
        ClickGUI(modules.groupBy { it.category }.map { (category, modules) ->
            Panel(category, modules, AdriftClickGUI.panelData.getOrPut(category.name) { PanelData(10, 10) })
        })
    }
    //?} else
    //val clickGUI get() = ClickGUI

    override fun onInitializeClient() {
        println("Adrift initialized!")

        // Register commands by adding to the array
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            arrayOf(adriftCommand).forEach { commodore -> commodore.register(dispatcher) }
        }

        // Register objects to event bus by adding to the list
        listOf(this, SlayerUtils).forEach { EventBus.subscribe(it) }
        //? if >=26.3
        EventBus.subscribe(JoinAlert)

        ModuleManager.registerModules(ModuleConfig("Adrift.json"), *modules.toTypedArray())
    }
}
