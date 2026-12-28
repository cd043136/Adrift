package dev.cd.adrift.commands

import com.github.stivais.commodore.Commodore
import com.github.stivais.commodore.utils.GreedyString
import com.odtheking.odin.OdinMod.mc
import com.odtheking.odin.utils.modMessage
import dev.cd.adrift.Adrift
//? if >=26.3 {
import dev.cd.adrift.features.impl.rift.AdriftClickGUI
import dev.cd.adrift.utils.adriftMessage
//?}

// Commands are handled via https://github.com/Stivais/Commodore
val adriftCommand = Commodore("adrift", "ad") {

    runs {
        // delayed, closing the chat would close the GUI too
        mc.schedule { mc.setScreenAndShow(Adrift.clickGUI) }
    }

    //? if >=26.3 {
    // clicked in the join alert
    literal("disablealert").runs {
        AdriftClickGUI.disableJoinAlert()
        adriftMessage("Join alert disabled")
    }
    //?}

    runs { greedy: GreedyString ->
        modMessage("Command with parameter executed: ${greedy.string}")
    }
}