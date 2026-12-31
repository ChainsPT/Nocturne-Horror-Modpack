package pt.nocturne.core.survival;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import pt.nocturne.core.event.NocturneSharedState;
import pt.nocturne.core.registry.NocturneSounds;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BleedingManager {
	private static final Map<UUID, Float> lastHealth = new HashMap<>();
	private static final Map<UUID, Integer> bleedTicksLeft = new HashMap<>();
	private static int tickCounter = 0;

	private BleedingManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(BleedingManager::onServerTick);
	}

	public static void inflictBleeding(ServerPlayer player, int durationTicks) {
		if (player.isCreative() || player.isSpectator()) return;
		UUID id = player.getUUID();
		int prev = bleedTicksLeft.getOrDefault(id, 0);
		bleedTicksLeft.put(id, Math.max(prev, durationTicks));
		NocturneSharedState.setPlayerBleeding(id, true);
		if (prev <= 0) {
			player.sendSystemMessage(
				Component.literal("[Trauma] You are BLEEDING! Use a Bandage or Medkit immediately!"),
				false
			);
		}
	}

	public static boolean stopBleeding(ServerPlayer player) {
		UUID id = player.getUUID();
		boolean wasBleeding = bleedTicksLeft.remove(id) != null;
		NocturneSharedState.setPlayerBleeding(id, false);
		return wasBleeding;
	}

	public static boolean isBleeding(UUID playerId) {
		return bleedTicksLeft.getOrDefault(playerId, 0) > 0;
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) continue;
			UUID id = player.getUUID();
			float hp = player.getHealth();

			if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
				stopBleeding(player);
				lastHealth.put(id, hp);
				continue;
			}

			// Detect sudden wound damage (>= 3.0 HP lost in a tick)
			float prevHp = lastHealth.getOrDefault(id, hp);
			float lost = prevHp - hp;
			lastHealth.put(id, hp);

			if (lost >= 3.0f && !isBleeding(id)) {
				List<LivingEntity> nearbyHostiles = level.getEntitiesOfClass(
					LivingEntity.class,
					player.getBoundingBox().inflate(10.0),
					e -> e != player && e.isAlive() && !e.getType().getCategory().isFriendly()
				);
				boolean anomalyHit = false;
				for (LivingEntity h : nearbyHostiles) {
					if (h.hasCustomName()) {
						anomalyHit = true;
						break;
					}
				}
				float chance = anomalyHit ? 0.65f : (!nearbyHostiles.isEmpty() ? 0.30f : (lost >= 6.0f ? 0.45f : 0.0f));
				if (chance > 0.0f && level.getRandom().nextFloat() < chance) {
					inflictBleeding(player, 360 + level.getRandom().nextInt(160));
				}
			}

			int left = bleedTicksLeft.getOrDefault(id, 0);
			if (left > 0) {
				left--;
				if (left <= 0) {
					bleedTicksLeft.remove(id);
					NocturneSharedState.setPlayerBleeding(id, false);
					player.sendSystemMessage(Component.literal("[Trauma] The bleeding finally clots."), true);
					continue;
				}
				bleedTicksLeft.put(id, left);

				if (tickCounter % 12 == 0) {
					level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 0.6, player.getZ(), 2, 0.2, 0.3, 0.2, 0.006);
				}

				// Bleed drain: -1.0 HP every 3.5 seconds (stops at 2.0 HP floor so it creates lethal tension without unfair instant ticks)
				if (tickCounter % 70 == 0 && hp > 2.0f) {
					float nextHp = Math.max(2.0f, hp - 1.0f);
					player.setHealth(nextHp);
					lastHealth.put(id, nextHp);
					level.playSound(null, player.getX(), player.getY(), player.getZ(), NocturneSounds.HEARTBEAT_THUMP, SoundSource.PLAYERS, 0.32f, 0.88f);
				}
			}
		}
	}
}
