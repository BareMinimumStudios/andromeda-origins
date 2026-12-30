package andromeda.origins.mixin.compat

import andromeda.origins.compat.IncapacitatedCompat
import andromeda.origins.config.AndromedaConfigRuntime
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Pseudo
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Coerce
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

/** Optional Incapacitated hooks for food and downed-state recovery. */
@Pseudo
@Mixin(targets = ["com.cartoonishvillain.incapacitated.events.AbstractedIncapacitation"], remap = false)
object IncapacitatedFoodMixin {
    @JvmStatic
    @Inject(method = ["eat"], at = [At("HEAD")], cancellable = true, remap = false, require = 1)
    private fun `andromeda_origins$blockFoodBypass`(entity: LivingEntity, stack: ItemStack, ci: CallbackInfo) {
        if (AndromedaConfigRuntime.get().blockIncapacitatedFoodBypass
            && (stack.`is`(Items.GOLDEN_APPLE) || stack.`is`(Items.ENCHANTED_GOLDEN_APPLE)
                || stack.`is`(Items.GOLDEN_CARROT))) ci.cancel()
    }

    // Another death-prevention hook may run before Adrenaline. Check only after
    // Incapacitated has finished writing the result of the bleed-out attempt.
    @JvmStatic
    @Inject(method = ["killFromTimeout"], at = [At("RETURN")], remap = false, require = 0)
    private fun `andromeda_origins$afterTimeout`(player: Player, @Coerce data: Any, ci: CallbackInfo) {
        if (player is ServerPlayer) IncapacitatedCompat.clearExpiredDownEffects(player)
    }
}
