package andromeda.origins.compat

import andromeda.origins.platform.Platform
import dev.overgrown.apoli.power.PowerContainer
import dev.overgrown.apoli.power.PowerResources
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer

object FiguraCompatManager {
    val MORTAL_RESOLVE_RESOURCE = id("humanity/figura_mortal_resolve")
    private val hooks = (1..5).associate { id("common/figura_$it") to "andromeda_figura_$it" }

    private fun id(path: String) = ResourceLocation.fromNamespaceAndPath("andromeda_origins", path)

    fun register() {
        Platform.join { handler, _, server -> server.execute { syncTags(handler.player) } }
        Platform.respawn { _, player, _ ->
            val powers = PowerContainer.of(player)
            for ((resource, tag) in hooks) {
                if (powers != null) clear(powers, resource)
                player.removeTag(tag)
            }
            if (powers != null) clear(powers, MORTAL_RESOLVE_RESOURCE)
        }
    }

    // Resource on_change actions only run on transitions. Repair persisted tags on load.
    fun syncTags(player: ServerPlayer) {
        val powers = PowerContainer.of(player) ?: return
        for ((resource, tag) in hooks) {
            if (PowerResources.read(powers, resource).orElse(0.0) > 0.0) {
                player.addTag(tag)
            } else {
                player.removeTag(tag)
            }
        }
    }

    private fun clear(powers: PowerContainer, resource: ResourceLocation) {
        if (PowerResources.read(powers, resource).orElse(0.0) != 0.0) {
            PowerResources.write(powers, resource, 0.0)
        }
    }

    fun setResource(player: ServerPlayer, resource: ResourceLocation, value: Int) {
        PowerResources.write(PowerContainer.of(player), resource, value.toDouble())
    }
}
