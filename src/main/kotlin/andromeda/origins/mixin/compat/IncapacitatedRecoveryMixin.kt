package andromeda.origins.mixin.compat

import andromeda.origins.compat.IncapacitatedCompat
import com.llamalad7.mixinextras.sugar.Local
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Pseudo
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Pseudo
@Mixin(targets = ["com.cartoonishvillain.incapacitated.events.AbstractedIncapacitation"], remap = false)
object IncapacitatedRecoveryMixin {
    // Another death-prevention hook may run before Adrenaline. Check only after
    // Incapacitated has finished writing the result of the bleed-out attempt.
    @JvmStatic
    @Inject(method = ["killFromTimeout"], at = [At("RETURN")], remap = false, require = 0)
    private fun `andromeda_origins$afterTimeout`(ci: CallbackInfo, @Local(argsOnly = true) player: Player) {
        if (player is ServerPlayer) IncapacitatedCompat.clearExpiredDownEffects(player)
    }
}
