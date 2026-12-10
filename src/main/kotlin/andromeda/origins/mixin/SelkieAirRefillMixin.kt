package andromeda.origins.mixin

import andromeda.origins.compat.SelkieBreath
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

@Mixin(LivingEntity::class)
abstract class SelkieAirRefillMixin {
    @Inject(method = ["decreaseAirSupply"], at = [At("HEAD")], cancellable = true)
    private fun `andromeda$clampAirAfterOriginChange`(air: Int, cir: CallbackInfoReturnable<Int>) {
        val player = (this as Any) as? Player ?: return
        val maxAir = player.maxAirSupply
        if (air > maxAir) cir.returnValue = maxAir - 1
    }

    @Inject(method = ["increaseAirSupply"], at = [At("RETURN")], cancellable = true)
    private fun `andromeda$refillSelkieAirSupply`(air: Int, cir: CallbackInfoReturnable<Int>) {
        val player = (this as Any) as? Player ?: return
        if (SelkieBreath.isActive(player)) {
            cir.returnValue = player.maxAirSupply
        }
    }
}
