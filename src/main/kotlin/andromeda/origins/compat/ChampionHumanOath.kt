package andromeda.origins.compat

import dev.overgrown.apoli.power.PowerContainer
import dev.overgrown.apoli.power.PowerResources
import dev.overgrown.origins.storage.OriginStorage
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.projectile.ProjectileUtil
import net.minecraft.world.item.ItemStack
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.ItemEnchantments
import org.joml.Vector3f
import java.util.UUID

internal object ChampionHumanOath {
    val fractures = ResourceLocation.parse("andromeda_origins:champion/humanity_secondary_fractures")
    private const val REVIVE_LIMIT = 5
    private const val RECOVERY = "andromeda_stand_again_recovery"
    private const val USED = "andromeda_stand_again_used"
    private const val ENCHANT_READY = "andromeda_oath_enchant_ready"
    private const val HEAL_READY = "andromeda_oath_heal_ready"
    private val ailments = listOf(MobEffects.POISON, MobEffects.WEAKNESS, MobEffects.CONFUSION)
    private val utility = listOf(Enchantments.UNBREAKING, Enchantments.EFFICIENCY,
        Enchantments.FORTUNE, Enchantments.FEATHER_FALLING, Enchantments.RESPIRATION)
    private val combat = listOf(Enchantments.SHARPNESS, Enchantments.PROTECTION,
        Enchantments.POWER, Enchantments.IMPALING, Enchantments.DENSITY)
    private val crackle = SoundEvent.createVariableRangeEvent(ResourceLocation.parse("andromeda_origins:ability.humanity.stand_again_crackle"))
    private val light = DustParticleOptions(Vector3f(1f, .81f, .47f), .55f)
    private data class Channel(val target: UUID, val tick: Long, val held: Int)
    private val channels = mutableMapOf<UUID, Channel>()
    private data class Binding(val item: ItemStack, val tick: Long, val held: Int)
    private val bindings = mutableMapOf<UUID, Binding>()

    private fun now(player: ServerPlayer) = player.server.overworld().gameTime
    private fun stored(player: ServerPlayer, key: String) = OriginStorage.value(player, key)?.toLongOrNull() ?: 0L

    fun stage(player: ServerPlayer): Int =
        if (now(player) < stored(player, RECOVERY)) stored(player, USED).toInt().coerceIn(0, REVIVE_LIMIT) else 0

    fun showStage(player: ServerPlayer, stage: Int) {
        PowerResources.write(PowerContainer.of(player), fractures, stage.toDouble())
    }

    fun recordRevive(player: ServerPlayer, previous: Int) {
        val next = previous + 1
        OriginStorage.storeValue(player, USED, next.toString())
        OriginStorage.storeValue(player, RECOVERY, (now(player) + MortalResolveManager.DURATION_TICKS).toString())
        showStage(player, next)
        player.playSound(SoundEvents.PLAYER_HURT, .30f, 1.1f - next * .07f)
        player.serverLevel().playSound(null, player.x, player.y + .85, player.z, crackle,
            SoundSource.PLAYERS, .13f + .047f * next, 1.12f - .045f * next)
        player.serverLevel().sendParticles(light, player.x, player.y + player.bbHeight * .64, player.z,
            next + 1, .23, .19, .18, .012)
        player.displayClientMessage(Component.literal("Stand Again · ${REVIVE_LIMIT - next} remaining"), true)
    }

    fun canRevive(player: ServerPlayer, stage: Int): Boolean {
        if (stage < REVIVE_LIMIT) return true
        player.displayClientMessage(Component.literal("Stand Again is still recovering."), true)
        return false
    }

    fun clearChannel(player: ServerPlayer) {
        channels.remove(player.uuid)
        bindings.remove(player.uuid)
    }

    fun heal(player: ServerPlayer) {
        val tick = now(player)
        if (tick < stored(player, HEAL_READY) || IncapacitatedCompat.isDowned(player)) return
        val eye = player.eyePosition
        val reach = player.lookAngle.scale(5.0)
        val hit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(reach),
            player.boundingBox.expandTowards(reach).inflate(1.0),
            { it is ServerPlayer && it.isAlive && !it.isSpectator && player.hasLineOfSight(it) }, 25.0)
        val ally = hit?.entity as? ServerPlayer ?: return run { channels.remove(player.uuid); Unit }
        if (IncapacitatedCompat.isDowned(ally)) return run { channels.remove(player.uuid); Unit }
        val before = channels[player.uuid]
        if (before?.tick == tick) return
        val held = if (before?.target == ally.uuid && tick - before.tick <= 3) before.held + 1 else 1
        if (held < 20) {
            channels[player.uuid] = Channel(ally.uuid, tick, held)
            return
        }
        channels.remove(player.uuid)
        if (ally.health >= ally.maxHealth && ailments.none(ally::hasEffect)) return
        OriginStorage.storeValue(player, HEAL_READY, (tick + 20 * 60).toString())
        ally.heal(6f)
        ailments.forEach(ally::removeEffect)
        player.serverLevel().sendParticles(light, ally.x, ally.y + ally.bbHeight * .57, ally.z,
            5, .18, .28, .18, .015)
        player.serverLevel().playSound(null, ally.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
            SoundSource.PLAYERS, .3f, 1.22f)
    }

    fun enchant(player: ServerPlayer) {
        if (IncapacitatedCompat.isDowned(player)) return
        val tick = now(player)
        if (tick < stored(player, ENCHANT_READY)) {
            if (tick % 20 == 0L) player.displayClientMessage(Component.literal("The oath needs time before it can bind another item."), true)
            return
        }
        val item = player.mainHandItem
        if (item.isEmpty || item.count != 1) return
        val before = bindings[player.uuid]
        if (before?.tick == tick) return
        val held = if (before != null && tick - before.tick <= 3 && ItemStack.matches(before.item, item)) before.held + 1 else 1
        if (held < 30) {
            bindings[player.uuid] = Binding(if (held == 1) item.copy() else before!!.item, tick, held)
            return
        }
        bindings.remove(player.uuid)
        val registry = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
        val existing = item.enchantments
        val eligible = (utility + combat).mapNotNull { key ->
            val enchantment = registry.getHolder(key).orElse(null) ?: return@mapNotNull null
            val value = enchantment.value()
            val level = existing.getLevel(enchantment)
            val maximum = value.maxLevel + if (key in utility) 1 else 0
            if (level >= maximum || !value.canEnchant(item) ||
                existing.keySet().any { it != enchantment && !Enchantment.areCompatible(it, enchantment) }) null
            else enchantment to level
        }
        val (enchantment, level) = eligible.maxByOrNull { it.second } ?: run {
            player.displayClientMessage(Component.literal("The oath finds no compatible enchantment to strengthen."), true)
            return
        }
        val updated = ItemEnchantments.Mutable(existing)
        updated.set(enchantment, level + 1)
        EnchantmentHelper.setEnchantments(item, updated.toImmutable())
        OriginStorage.storeValue(player, ENCHANT_READY, (tick + 20 * 60 * 20).toString())
        player.swing(InteractionHand.MAIN_HAND, true)
        val hand = player.eyePosition.add(player.lookAngle.scale(.55)).add(0.0, -.48, 0.0)
        player.serverLevel().sendParticles(light, hand.x, hand.y, hand.z, 5, .09, .09, .09, .012)
        player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .35f, .83f)
        player.displayClientMessage(Enchantment.getFullname(enchantment, level + 1), true)
    }
}
