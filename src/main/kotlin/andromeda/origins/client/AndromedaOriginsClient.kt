package andromeda.origins.client

import andromeda.origins.client.config.AndromedaFzzyConfigClient
import net.minecraft.client.KeyMapping
import org.lwjgl.glfw.GLFW

object AndromedaOriginsClient {
    fun initialize() {
        VersionHandshakeClient.register()
        AndromedaFzzyConfigClient.register()
        VeilStepClient.register()
        VeilStepVisuals.register()
        DawnquiverClientCompat.register()
        DawnbreakerFxClient.register()
        OriginFxRenderer.register()
    }

    // Apoli reuses existing mapping IDs. Register once before options load so
    // Controls and saved bindings also work outside a server session.
    fun registerKeys(register: (KeyMapping) -> Unit) {
        fun bind(id: String, defaultKey: Int = GLFW.GLFW_KEY_UNKNOWN) {
            register(KeyMapping("key.andromeda_origins.$id", defaultKey, "category.andromeda_origins"))
        }
        bind("toggle", GLFW.GLFW_KEY_C)
        bind("begone")
        bind("dawnbreaker")
        bind("kneel")
        bind("measured_step")
        bind("seraphs_draw")
        bind("stillwater")
    }
}
