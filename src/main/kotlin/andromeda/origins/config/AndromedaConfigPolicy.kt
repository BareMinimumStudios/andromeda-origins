package andromeda.origins.config

import andromeda.origins.AndromedaOrigins
import dev.overgrown.origins.component.PlayerOriginsAttachment
import dev.overgrown.origins.component.PlayerOriginsImpl
import java.util.Set as JavaSet
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player


 /** IDs and grouping rules for safe, player-facing configuration.  */
object AndromedaConfigPolicy {
    val ORIGIN_LAYER: ResourceLocation = ResourceLocation.fromNamespaceAndPath("origins", "origin")
    private val LAVATURA = ResourceLocation.fromNamespaceAndPath("origins", "lavatura")
    val CONFIG_SUPPRESSION_SOURCE: ResourceLocation = ResourceLocation.fromNamespaceAndPath(AndromedaOrigins.MOD_ID, "config_disabled")

    val STANDARD_ORIGINS: MutableList<ResourceLocation> = OriginConfigCatalog.standardIds()
    val CHAMPION_ORIGINS: MutableList<ResourceLocation> = OriginConfigCatalog.championIds()
    val STOCK_ORIGINS: MutableList<ResourceLocation> = OriginConfigCatalog.stockIds()

    val IRON_WEAKNESS: ResourceLocation = andromeda("common/ironweakness")
    val IRON_WEAKNESS_HELPERS: MutableSet<ResourceLocation> = JavaSet.of<ResourceLocation>(
    andromeda("common/witheringironweakness"), andromeda("common/witheringironhit")
    )

    fun isAndromedaOrigin(id: ResourceLocation?): Boolean {
        return OriginConfigCatalog.isAndromedaOrigin(id)
    }

    fun isStockOrigin(id: ResourceLocation?): Boolean {
        return OriginConfigCatalog.isStockOrigin(id)
    }

    fun isOriginEnabled(id: ResourceLocation, state: AndromedaConfigState): Boolean {
        if (id == LAVATURA) return false
        if (isAndromedaOrigin(id)) return !state.disabledAndromedaOrigins.contains(id)
        if (isStockOrigin(id)) {
            return state.enableStockOvergrownOrigins && !state.disabledStockOrigins.contains(id)
        }
        return true // Do not interfere with third-party Origin addons/layers.
    }

    fun filterPrimaryLayer(input: MutableList<ResourceLocation>, state: AndromedaConfigState): MutableList<ResourceLocation> {
        if (input.isEmpty()) return input
        return input.stream().filter { id: ResourceLocation -> isOriginEnabled(id, state)} .toList()
    }

     /** Maps implementation companions back to their single admin-facing weakness control.  */
    fun controlPower(power: ResourceLocation): ResourceLocation {
        if (IRON_WEAKNESS_HELPERS.contains(power)) return IRON_WEAKNESS
        return power
    }

    fun configurablePowers(originId: ResourceLocation?): MutableSet<ResourceLocation> {
        return OriginConfigCatalog.configurablePowers(originId)
    }

    fun isConfigurablePower(originId: ResourceLocation, power: ResourceLocation): Boolean {
        val control: ResourceLocation = controlPower(power)
        if (OriginConfigCatalog.NON_CONFIGURABLE_INFRASTRUCTURE.contains(control)) return false
        return configurablePowers(originId).contains(control)
    }

    fun shouldSuppressPower(owner: Entity, power: ResourceLocation, state: AndromedaConfigState): Boolean {
        val player = owner as? Player
        if (player == null) return false
        if (AndromedaOrigins.MOD_ID != power.getNamespace()) return false
        val origins: PlayerOriginsImpl? = PlayerOriginsAttachment.get(owner)
        if (origins == null) return false
        val originId: ResourceLocation? = origins.getOrigin(ORIGIN_LAYER)
        if (originId == null || !isAndromedaOrigin(originId)) return false
        val control: ResourceLocation = controlPower(power)
        return isConfigurablePower(originId, control) && state.powerDisabled(originId, control)
    }

    fun andromeda(path: String): ResourceLocation {
        return OriginConfigCatalog.andromeda(path)
    }
}
