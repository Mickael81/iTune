// menu rows contributed by switched-on modules for quick access from the player menu

package com.darkxvenom.itune.modules.skin

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

@Immutable
class ModuleMenuAction(val moduleId: String, val skin: ModuleSkin, val action: SkinAction)

object ModuleMenu {
    var actions: List<ModuleMenuAction> by mutableStateOf(emptyList())
        private set

    internal fun publish(skins: List<ModuleSkin>) {
        val next = skins.flatMap { skin -> skin.actions.map { ModuleMenuAction(skin.moduleId, skin, it) } }
        if (next.map { it.moduleId to it.action } != actions.map { it.moduleId to it.action }) actions = next
    }
}
