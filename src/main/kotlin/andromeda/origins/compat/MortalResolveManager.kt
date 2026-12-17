package andromeda.origins.compat

import andromeda.origins.compat.EnhancedFxCompat
import andromeda.origins.compat.FiguraCompatManager
import andromeda.origins.compat.IncapacitatedCompat
import andromeda.origins.compat.MortalResolveEffects
import andromeda.origins.platform.DamageCallback
import andromeda.origins.platform.JoinCallback
import andromeda.origins.platform.Platform
import andromeda.origins.platform.RespawnCallback
import dev.overgrown.origins.storage.OriginStorage
import java.util.HashMap
import java.util.HashSet
import java.util.UUID
import java.util.function.Consumer
import kotlin.math.max
import kotlin.math.min
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.LivingEntity


 /**
 * Server-side lifetime tracking for Humanity's Mortal Resolve final stand.
 *
 * Origin storage preserves the world-time deadline across reconnects and server restarts.
 * Death and Origin cleanup clear it so a copied countdown cannot kill a respawned player.
 * A command tag mirrors the active state while the runtime maps drive per-tick effects.
 */
object MortalResolveManager {
    private const val ACTIVE_TAG: String = "andromeda_mortal_resolve"
    private const val CHAMPION_ACTIVE_TAG: String = "andromeda_champion_mortal_resolve"
    private const val FINAL_DEATH_PENDING_TAG: String = "andromeda_mortal_resolve_restore_incap"
    val DURATION_TICKS: Int = 20 * 60

    private val ACTIVE: MutableMap<UUID, Int> = HashMap<UUID, Int>()
    private val CHAMPION_ACTIVE: MutableMap<UUID, Int> = HashMap<UUID, Int>()
    private val FINAL_DEATH_PENDING: MutableSet<UUID> = HashSet<UUID>()

    private const val DEADLINE_KEY: String = "andromeda_mortal_resolve_deadline"
    private const val CHAMPION_DEADLINE_KEY: String = "andromeda_champion_mortal_resolve_deadline"

    private fun remaining(player: ServerPlayer, key: String?): Int {
        try {
            val value: String? = OriginStorage.value(player, key)
            if (value == null) return 0
            return max(0L, min(DURATION_TICKS.toLong(), value.toLong() - player.server.overworld().getGameTime())).toInt()
        }catch (exception: NumberFormatException) {
            return 0
        }
    }

    fun register() {
        Platform.serverStopped(Consumer callback@ { server: MinecraftServer -> ACTIVE.clear()
        CHAMPION_ACTIVE.clear()
        FINAL_DEATH_PENDING.clear()

        })
        Platform.disconnect { handler, _ ->
            // Tags and stored deadlines retain offline finality; runtime effects need no offline entry.
            ACTIVE.remove(handler.player.uuid)
            CHAMPION_ACTIVE.remove(handler.player.uuid)
            FINAL_DEATH_PENDING.remove(handler.player.uuid)
        }
        Platform.serverTick(Consumer callback@ { server: MinecraftServer ->
            // Only active final-stand entries are visited here. Restart recovery is handled by the
            // player-join event below, avoiding an all-online-player scan every server tick.
        val iterator: MutableIterator<MutableMap.MutableEntry<UUID, Int>> = ACTIVE.entries.iterator()
        while (iterator.hasNext()) {
            val entry: MutableMap.MutableEntry<UUID, Int> = iterator.next()
            val player: ServerPlayer? = server.getPlayerList().getPlayer(entry.key)
            val remaining: Int = entry.value

                            // Time continues to pass while disconnected. Once the player returns, an expired
                // final stand resolves immediately instead of allowing logout to avoid the death.
            if (player == null) {
                iterator.remove()
                continue
            }

                            // A real death before the timer expires already fulfills Mortal Resolve's finality.
                // The respawn callback below also clears the mirrored command tag.
            if (!player.isAlive()) {
                OriginStorage.clear(player, DEADLINE_KEY)
                player.removeTag(ACTIVE_TAG)
                FiguraCompatManager.setResource(player, FiguraCompatManager.MORTAL_RESOLVE_RESOURCE, 0)
                iterator.remove()
                continue
            }

            if (!player.getTags().contains(ACTIVE_TAG)) {
                OriginStorage.clear(player, DEADLINE_KEY)
                MortalResolveEffects.stopHeartbeat(player)
                FiguraCompatManager.setResource(player, FiguraCompatManager.MORTAL_RESOLVE_RESOURCE, 0)
                iterator.remove()
                continue
            }

                            // Let the initial burst breathe for a moment, then leave a sparse upward trail
                // for the first 1.5 seconds. Five-tick spacing keeps this cosmetic effect cheap.
            val elapsed: Int = DURATION_TICKS - remaining
            if (elapsed >= 5 && elapsed <= 30 && elapsed % 5 == 0) {
                MortalResolveEffects.playAfterglow(player)
            }

                            // Refresh the short custom heartbeat at the Human's current position every 1.5s.
                // This avoids the old long positional sound becoming inaudible as the player moved.
            if (elapsed > 0 && elapsed % 30 == 0) {
                MortalResolveEffects.playHeartbeatPulse(player)
            }

                            // Cosmetic escalation: the borrowed minute grows increasingly unstable as it runs out.
            if (remaining == 800) {
                EnhancedFxCompat.play(player, "humanity.mortal_resolve_stage_1")
            } else if (remaining == 400) {
                EnhancedFxCompat.play(player, "humanity.mortal_resolve_stage_2")
            } else if (remaining == 200) {
                EnhancedFxCompat.play(player, "humanity.mortal_resolve_stage_3")
            }

            if (remaining <= 1) {
                iterator.remove()
                OriginStorage.clear(player, DEADLINE_KEY)
                FINAL_DEATH_PENDING.add(player.getUUID())
                player.addTag(FINAL_DEATH_PENDING_TAG)
                                    // Keep ACTIVE_TAG present until the death attempt has been evaluated.
                    // Indomitable and other standard-Human finality guards key off this tag;
                    // removing it before player.kill() reopened prevent-death for one call.
                IncapacitatedCompat.forceMortalResolveDeath(player)
            } else {
                entry.setValue(remaining - 1)
            }
        }

        val championIterator: MutableIterator<MutableMap.MutableEntry<UUID, Int>> = CHAMPION_ACTIVE.entries.iterator()
        while (championIterator.hasNext()) {
            val entry: MutableMap.MutableEntry<UUID, Int> = championIterator.next()
            val player: ServerPlayer? = server.getPlayerList().getPlayer(entry.key)
            val remaining: Int = entry.value

            if (player == null) {
                championIterator.remove()
                continue
            }

            if (!player.isAlive() || !player.getTags().contains(CHAMPION_ACTIVE_TAG)) {
                OriginStorage.clear(player, CHAMPION_DEADLINE_KEY)
                player.removeTag(CHAMPION_ACTIVE_TAG)
                MortalResolveEffects.stopHeartbeat(player)
                FiguraCompatManager.setResource(player, FiguraCompatManager.MORTAL_RESOLVE_RESOURCE, 0)
                championIterator.remove()
                continue
            }

            val elapsed: Int = DURATION_TICKS - remaining
            if (elapsed >= 5 && elapsed <= 30 && elapsed % 5 == 0) {
                MortalResolveEffects.playAfterglow(player)
            }
            if (elapsed > 0 && elapsed % 30 == 0) {
                MortalResolveEffects.playHeartbeatPulse(player)
            }
            if (remaining == 800) {
                EnhancedFxCompat.play(player, "humanity.mortal_resolve_stage_1")
            } else if (remaining == 400) {
                EnhancedFxCompat.play(player, "humanity.mortal_resolve_stage_2")
            } else if (remaining == 200) {
                EnhancedFxCompat.play(player, "humanity.mortal_resolve_stage_3")
            }

            if (remaining <= 1) {
                championIterator.remove()
                OriginStorage.clear(player, CHAMPION_DEADLINE_KEY)
                player.removeTag(CHAMPION_ACTIVE_TAG)
                MortalResolveEffects.stopHeartbeat(player)
                FiguraCompatManager.setResource(player, FiguraCompatManager.MORTAL_RESOLVE_RESOURCE, 0)
            } else {
                entry.setValue(remaining - 1)
            }
        }

        })

                // Fabric fires this before ServerPlayer's death processing. Preparing Incapacitated's
        // counter here means its own death hook sees Mortal Resolve deaths as final without needing
        // a cross-mod Mixin-order dependency.
        Platform.death(DamageCallback callback@ {
        entity: LivingEntity, damageSource: DamageSource, damageAmount: Float ->
         if (entity !is ServerPlayer) {
            return@callback true
        }
        if (entity.getTags().contains(ACTIVE_TAG)) {
            MortalResolveEffects.stopHeartbeat(entity)
            FINAL_DEATH_PENDING.add(entity.getUUID())
            entity.addTag(FINAL_DEATH_PENDING_TAG)
            IncapacitatedCompat.prepareMortalResolveDeath(entity)
        }
        if (entity.getTags().contains(CHAMPION_ACTIVE_TAG)) {
            stopChampion(entity)
        }
        true
        })

        Platform.respawn(RespawnCallback callback@ { oldPlayer: ServerPlayer, newPlayer: ServerPlayer, alive: Boolean -> val mortalResolveDeath: Boolean = FINAL_DEATH_PENDING.remove(oldPlayer.getUUID())
        || oldPlayer.getTags().contains(ACTIVE_TAG)
        || oldPlayer.getTags().contains(FINAL_DEATH_PENDING_TAG)
        || newPlayer.getTags().contains(FINAL_DEATH_PENDING_TAG)
        oldPlayer.removeTag(FINAL_DEATH_PENDING_TAG)
        newPlayer.removeTag(FINAL_DEATH_PENDING_TAG)
        stop(newPlayer)
        stopChampion(newPlayer)
        if (mortalResolveDeath) {
            IncapacitatedCompat.restorePostMortalResolveState(newPlayer)
        } else {
            IncapacitatedCompat.repairUnlimitedDownCounter(newPlayer)
        }

        })

                // Normalize Incapacitated's unlimited-down sentinel when the server play handler is ready. Using the long-lived
        // networking join event keeps this compatible with the project's Fabric API baseline.
        Platform.join(JoinCallback callback@ { handler: ServerGamePacketListenerImpl, sender: Any?, server: MinecraftServer -> val player: ServerPlayer = handler.getPlayer()
        if (player.getTags().contains(FINAL_DEATH_PENDING_TAG)) {
            player.removeTag(FINAL_DEATH_PENDING_TAG)
            stop(player)
            IncapacitatedCompat.restorePostMortalResolveState(player)
            return@callback
        }

                    // Command tags survive a normal server restart while the in-memory timer maps do not.
            // Re-arm only this joining player instead of scanning every online player every tick.
        if (player.getTags().contains(ACTIVE_TAG) && !ACTIVE.containsKey(player.getUUID())) {
            ACTIVE.put(player.getUUID(), remaining(player, DEADLINE_KEY))
        }
        if (player.getTags().contains(CHAMPION_ACTIVE_TAG)
        && !CHAMPION_ACTIVE.containsKey(player.getUUID())) {
            CHAMPION_ACTIVE.put(player.getUUID(), remaining(player, CHAMPION_DEADLINE_KEY))
        }

        if (!isActive(player)) {
            IncapacitatedCompat.repairUnlimitedDownCounter(player)
            if (!isChampionActive(player)) {
                FiguraCompatManager.setResource(player, FiguraCompatManager.MORTAL_RESOLVE_RESOURCE, 0)
            }
        }

        })
    }

    fun isActive(player: ServerPlayer): Boolean {
        return ACTIVE.containsKey(player.getUUID()) || player.getTags().contains(ACTIVE_TAG)
    }

    fun start(player: ServerPlayer) {
        OriginStorage.storeValue(player, DEADLINE_KEY, (player.server.overworld().getGameTime() + DURATION_TICKS).toString())
        ACTIVE.put(player.getUUID(), DURATION_TICKS)
        player.addTag(ACTIVE_TAG)
        FiguraCompatManager.setResource(player, FiguraCompatManager.MORTAL_RESOLVE_RESOURCE, 1)
    }

    fun isChampionActive(player: ServerPlayer): Boolean {
        return CHAMPION_ACTIVE.containsKey(player.getUUID())
        || player.getTags().contains(CHAMPION_ACTIVE_TAG)
    }

    fun startChampion(player: ServerPlayer) {
        OriginStorage.storeValue(player, CHAMPION_DEADLINE_KEY, (player.server.overworld().getGameTime() + DURATION_TICKS).toString())
        CHAMPION_ACTIVE.put(player.getUUID(), DURATION_TICKS)
        player.addTag(CHAMPION_ACTIVE_TAG)
        FiguraCompatManager.setResource(player, FiguraCompatManager.MORTAL_RESOLVE_RESOURCE, 1)
    }

    fun stopChampion(player: ServerPlayer) {
        if (CHAMPION_ACTIVE.containsKey(player.getUUID())
        || player.getTags().contains(CHAMPION_ACTIVE_TAG)) {
            MortalResolveEffects.stopHeartbeat(player)
        }
        OriginStorage.clear(player, CHAMPION_DEADLINE_KEY)
        CHAMPION_ACTIVE.remove(player.getUUID())
        player.removeTag(CHAMPION_ACTIVE_TAG)
        FiguraCompatManager.setResource(player, FiguraCompatManager.MORTAL_RESOLVE_RESOURCE, 0)
    }

    fun stop(player: ServerPlayer) {
        if (ACTIVE.containsKey(player.getUUID()) || player.getTags().contains(ACTIVE_TAG)) {
            MortalResolveEffects.stopHeartbeat(player)
        }
        OriginStorage.clear(player, DEADLINE_KEY)
        ACTIVE.remove(player.getUUID())
        player.removeTag(ACTIVE_TAG)
        FiguraCompatManager.setResource(player, FiguraCompatManager.MORTAL_RESOLVE_RESOURCE, 0)
    }
}
