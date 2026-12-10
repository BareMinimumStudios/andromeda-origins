package andromeda.origins.mixin

import andromeda.origins.client.StandAgainFractureLayer
import net.minecraft.client.model.PlayerModel
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.LivingEntityRenderer
import net.minecraft.client.renderer.entity.player.PlayerRenderer
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(PlayerRenderer::class)
abstract class StandAgainPlayerRendererMixin(
    context: EntityRendererProvider.Context, model: PlayerModel<AbstractClientPlayer>, shadow: Float
) : LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>(context, model, shadow) {
    @Inject(method = ["<init>"], at = [At("TAIL")])
    private fun addFractures(context: EntityRendererProvider.Context, slim: Boolean, ci: CallbackInfo) {
        addLayer(StandAgainFractureLayer(this, slim))
    }
}
