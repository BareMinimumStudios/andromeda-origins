package andromeda.origins.compat

import andromeda.origins.platform.Platform
import dev.overgrown.apoli.power.PowerContainer
import dev.overgrown.apoli.power.PowerResources
import dev.overgrown.origins.origin.OriginView
import dev.overgrown.origins.storage.OriginStorage
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3
import org.joml.Vector3f
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal object ChampionVeilborn {
    val power = ResourceLocation.parse("andromeda_origins:champion/veilborn_refinements")
    val returnLock = ResourceLocation.parse("andromeda_origins:champion/veilborn_refinements_return_lock")
    private val dispatchLock = ResourceLocation.parse("andromeda_origins:champion/veilborn_refinements_dispatch_lock")
    private val origin = ResourceLocation.parse("andromeda_origins:champion_veilborn")
    private const val GUARD_READY = "andromeda_veil_guard_ready"
    private const val REFLECTION_READY = "andromeda_veil_reflection_ready"
    private val guards = mutableMapOf<UUID, Long>()
    private val marks = mutableMapOf<Pair<UUID, UUID>, Long>()
    private val violet = DustParticleOptions(Vector3f(.47f, .23f, .79f), .65f)
    private val pale = DustParticleOptions(Vector3f(.79f, .63f, 1f), .48f)

    fun enabled(player: Player): Boolean {
        if (!OriginView.chosen(player).containsValue(origin)) return false
        val container = PowerContainer.of(player) ?: return false
        return container.hasPower(power) && !container.isSuppressed(power)
    }

    fun lockSneakingInput(container: PowerContainer) {
        if (container.hasPower(dispatchLock)) PowerResources.write(container, dispatchLock, 3.0)
    }

    private fun tick(player: ServerPlayer) = player.server.overworld().gameTime
    private fun ready(player: ServerPlayer, key: String) = (OriginStorage.value(player, key)?.toLongOrNull() ?: 0L) <= tick(player)
    private fun delay(player: ServerPlayer, key: String, ticks: Int) =
        OriginStorage.storeValue(player, key, (tick(player) + ticks).toString())

    fun register() {
        Platform.serverTick { server ->
            if (server.tickCount % 20 == 0) {
                val now = server.overworld().gameTime
                guards.values.removeIf { it <= now }
                marks.values.removeIf { it <= now }
            }
        }
        Platform.disconnect { handler, server -> server.execute { clear(handler.player) } }
        Platform.respawn { old, _, _ -> clear(old) }
        Platform.serverStopped {
            guards.clear()
            marks.clear()
        }
    }

    fun clear(player: ServerPlayer) {
        guards.remove(player.uuid)
        marks.keys.removeIf { it.first == player.uuid || it.second == player.uuid }
    }

    fun mark(actor: ServerPlayer, target: LivingEntity, seconds: Int) {
        if (enabled(actor) && enemy(actor, target)) marks[actor.uuid to target.uuid] = tick(actor) + seconds * 20L
    }

    fun reflect(actor: ServerPlayer, target: LivingEntity) {
        if (!enabled(actor) || !enemy(actor, target) || !ready(actor, REFLECTION_READY)) return
        val key = actor.uuid to target.uuid
        if ((marks[key] ?: return) <= tick(actor)) return
        val powers = PowerContainer.of(target) ?: return
        if (powers.isSuppressed(VeilStepManager.REALITY_SHATTER) ||
            PowerResources.read(powers, VeilStepManager.REALITY_SHATTER_TIMER).orElse(0.0) <= 0.0) return
        marks.remove(key)
        delay(actor, REFLECTION_READY, 200)
        actor.heal(2f)
        val mid = target.position().add(0.0, target.bbHeight * .55, 0.0)
        val side = Vec3(-actor.lookAngle.z, 0.0, actor.lookAngle.x).normalize().scale(.25)
        for (i in 0..6) {
            val height = .16 * (i - 3)
            point(actor, mid.add(side.scale(if (i % 2 == 0) 1.0 else .35)).add(0.0, height, 0.0), if (i % 3 == 0) pale else violet)
        }
        actor.serverLevel().playSound(null, mid.x, mid.y, mid.z, SoundEvents.AMETHYST_BLOCK_CHIME,
            SoundSource.PLAYERS, .45f, .69f)
    }

    private fun enemy(actor: ServerPlayer, target: LivingEntity): Boolean =
        target !== actor && !actor.isAlliedTo(target) &&
            (target !is ServerPlayer || actor.server.isPvpAllowed && actor.canHarmPlayer(target))

    fun armGuard(player: ServerPlayer) {
        if (ready(player, GUARD_READY)) {
            guards[player.uuid] = tick(player) + 20
            delay(player, GUARD_READY, 400)
        }
    }

    fun absorb(player: ServerPlayer, source: DamageSource, amount: Float): Boolean {
        val expires = guards[player.uuid] ?: return false
        val attacker = source.entity as? LivingEntity ?: return false
        if (expires <= tick(player) || !enabled(player) || amount <= 0 || !enemy(player, attacker) ||
            source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY) || player.isInvulnerableTo(source)) return false
        guards.remove(player.uuid)
        val center = player.position().add(0.0, player.bbHeight * .5, 0.0)
        for (i in 0..10) {
            val angle = 2 * PI * i / 11
            val height = sin(angle) * .47
            point(player, center.add(cos(angle) * .52, height, sin(angle * 2) * .24), if (i % 3 == 0) pale else violet)
        }
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK,
            SoundSource.PLAYERS, .55f, .77f)
        return true
    }

    fun anchor(player: ServerPlayer, feet: Vec3, yaw: Float) {
        val angle = yaw * PI / 180
        val side = Vec3(cos(angle), 0.0, sin(angle))
        val shoulders = player.bbHeight * .72
        val h = player.bbHeight.toDouble()
        for ((x, y) in listOf(0.0 to .95, -.13 to .88, .13 to .88, -.28 to .72, .28 to .72,
            -.33 to .55, .33 to .55, -.14 to .42, .14 to .42, -.14 to .15, .14 to .15)) {
            point(player, feet.add(side.scale(x)).add(0.0, y * h, 0.0), if (y * h >= shoulders) pale else violet)
        }
    }

    fun returnFlash(player: ServerPlayer, feet: Vec3) {
        for (i in 0 until 15) {
            val angle = i * PI * 2 / 15
            point(player, feet.add(cos(angle) * .63, .13 + (i % 3) * .045, sin(angle) * .63), if (i % 3 == 0) pale else violet)
        }
        player.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, feet.x, feet.y + .85, feet.z, 7, .17, .42, .17, .045)
    }

    private fun point(player: ServerPlayer, pos: Vec3, dust: DustParticleOptions) {
        player.serverLevel().sendParticles(dust, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0)
    }
}
