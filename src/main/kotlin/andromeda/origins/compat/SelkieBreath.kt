package andromeda.origins.compat

import dev.overgrown.apoli.power.PowerContainer
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.player.Player

internal object SelkieBreath {
    const val MAX_AIR = 5 * 60 * 20
    private val aquaticTraits = ResourceLocation.parse("andromeda_origins:selkie/aquatic_traits")

    fun isActive(player: Player): Boolean {
        val powers = PowerContainer.of(player) ?: return false
        return powers.hasPower(aquaticTraits) && !powers.isSuppressed(aquaticTraits)
    }
}
