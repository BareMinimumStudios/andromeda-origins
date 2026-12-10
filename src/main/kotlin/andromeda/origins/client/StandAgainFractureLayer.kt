package andromeda.origins.client

import andromeda.origins.compat.ChampionHumanOath
import com.mojang.blaze3d.vertex.PoseStack
import dev.overgrown.apoli.power.PowerContainer
import dev.overgrown.apoli.power.PowerResources
import net.minecraft.client.model.PlayerModel
import net.minecraft.client.model.geom.builders.CubeDeformation
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.RenderLayerParent
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.ResourceLocation
import java.util.WeakHashMap
import kotlin.math.sin

internal class StandAgainFractureLayer(
    parent: RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>, slim: Boolean
) :
    RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>(parent) {

    private data class Pulse(val stage: Int, val start: Float)
    private val pulses = WeakHashMap<AbstractClientPlayer, Pulse>()

    private val skin = fractureModel(.26f, slim)
    private val wardrobe = fractureModel(1.15f, slim)

    override fun render(
        pose: PoseStack, buffers: MultiBufferSource, light: Int, player: AbstractClientPlayer,
        limbSwing: Float, limbAmount: Float, delta: Float, age: Float, yaw: Float, pitch: Float
    ) {
        if (player.isInvisible || player.isSpectator) return
        val container = PowerContainer.of(player) ?: return
        val stage = PowerResources.read(container, ChampionHumanOath.fractures).orElse(0.0).toInt()
        if (stage <= 0) {
            pulses.remove(player)
            return
        }
        val material = fractures.getOrNull(stage - 1) ?: return
        val previous = pulses[player]
        val pulse = if (previous?.stage == stage) previous else Pulse(stage, age).also { pulses[player] = it }
        val elapsed = age - pulse.start
        val strength = .18f + .09f * stage
        val alpha = if (elapsed in 0f..10f) {
            val envelope = 1f - elapsed / 10f
            (.70f + strength * envelope * sin(elapsed * 1.28f + .75f)).coerceIn(.26f, 1f)
        } else .70f
        val color = ((alpha * 255).toInt() shl 24) or 0xFFFFFF
        val overlay = if (hasFiguraAvatar(player)) wardrobe else skin
        parentModel.copyPropertiesTo(overlay)
        overlay.setAllVisible(true)
        overlay.renderToBuffer(pose, buffers.getBuffer(material), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color)
    }

    private companion object {
        private val figuraAvatar = runCatching {
            Class.forName("org.figuramc.figura.avatar.AvatarManager").getMethod("getLoadedAvatar", java.util.UUID::class.java)
        }.getOrNull()

        fun hasFiguraAvatar(player: AbstractClientPlayer): Boolean =
            runCatching { figuraAvatar?.invoke(null, player.uuid) != null }.getOrDefault(false)

        fun fractureModel(inflate: Float, slim: Boolean): PlayerModel<AbstractClientPlayer> =
            PlayerModel(PlayerModel.createMesh(CubeDeformation(inflate), slim).root.bake(64, 64), slim)

        val fractures = (1..5).map { stage ->
            RenderType.entityTranslucentEmissive(
                ResourceLocation.parse("andromeda_origins:textures/entity/stand_again/fracture_${stage}.png"),
                false
            )
        }
    }
}
