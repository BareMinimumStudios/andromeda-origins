package andromeda.origins.mixin

import andromeda.origins.compat.SelkieBreath
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable


@Mixin(Entity::class)
abstract class SelkieMaxAirMixin {
    @Inject(method = ["getMaxAirSupply"], at = [At("RETURN")], cancellable = true)
    private fun `andromeda$extendSelkieAirSupply`(cir: CallbackInfoReturnable<Int>) {
        val player = (this as Any) as? Player ?: return
        if (SelkieBreath.isActive(player)) {
            cir.returnValue = SelkieBreath.MAX_AIR
        }
    }
}
