package pt.nocturne.core.radio;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PocketRadioManager {
	private static final double MAX_RANGE = 28.0;
	private static final Map<UUID, Integer> nextBurstTick = new HashMap<>();
	private static final Map<UUID, Float> lastIntensity = new HashMap<>();
	private static int serverTicks = 0;

	private PocketRadioManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PocketRadioManager::onServerTick);
	}

	public static boolean isRadioLoud(ServerPlayer player) {
		return hasActiveRadio(player) && lastIntensity.getOrDefault(player.getUUID(), 0.0f) >= 0.30f;
	}

	private static void onServerTick(MinecraftServer server) {
		serverTicks++;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			UUID id = player.getUUID();
			if (!hasActiveRadio(player)) {
				lastIntensity.put(id, 0.0f);
				continue;
			}

			if (serverTicks < nextBurstTick.getOrDefault(id, 0)) {
				continue;
			}

			AABB scanArea = player.getBoundingBox().inflate(MAX_RANGE);
			List<LivingEntity> hostiles = player.level().getEntitiesOfClass(
				LivingEntity.class,
				scanArea,
				entity -> entity != player
					&& entity.isAlive()
					&& !entity.getType().getCategory().isFriendly()
			);

			if (hostiles.isEmpty()) {
				lastIntensity.put(id, 0.0f);
				nextBurstTick.put(id, serverTicks + 20);
				continue;
			}

			double nearestDist = MAX_RANGE;
			for (LivingEntity hostile : hostiles) {
				double d = Math.sqrt(hostile.distanceToSqr(player));
				if (d < nearestDist) {
					nearestDist = d;
				}
			}

			float intensity = (float) Math.clamp(1.0 - (nearestDist / MAX_RANGE), 0.0, 1.0);
			lastIntensity.put(id, intensity);
			var rand = player.getRandom();

			SoundEvent staticSound = (intensity >= 0.62f)
				? NocturneSounds.RADIO_STATIC_HIGH
				: NocturneSounds.RADIO_STATIC_LOW;

			// Gentle, non-intrusive analog volume (0.12 far -> 0.36 dangerously close)
			float vol = 0.12f + intensity * 0.24f;
			float pitch = 0.92f + rand.nextFloat() * 0.16f;

			player.level().playSound(
				null, player.getX(), player.getY(), player.getZ(),
				staticSound, SoundSource.PLAYERS,
				vol, pitch
			);

			boolean holdingRadio = player.getMainHandItem().is(NocturneItems.POCKET_RADIO_ON)
				|| player.getOffhandItem().is(NocturneItems.POCKET_RADIO_ON);
			if (holdingRadio) {
				String signal = intensity > 0.70f ? "[Radio] ### KSSSHHH ### (DANGER!)"
					: intensity > 0.38f ? "[Radio] ..ksshh..crk.. (Nearby)"
					: "[Radio] ...faint static...";
				player.sendSystemMessage(Component.literal(signal), true);
			}

			// Always spaced longer than the 0.60s audio clip so bursts NEVER overlap or buzz!
			// 55 ticks (~2.75s) when far -> 24 ticks (~1.2s) when right beside you
			int delay = Math.round(55.0f - intensity * 31.0f) + rand.nextInt(10);
			nextBurstTick.put(id, serverTicks + Math.max(24, delay));
		}
	}

	public static boolean hasActiveRadio(ServerPlayer player) {
		if (player.getOffhandItem().is(NocturneItems.POCKET_RADIO_ON)) {
			return true;
		}
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (inv.getItem(i).is(NocturneItems.POCKET_RADIO_ON)) {
				return true;
			}
		}
		return false;
	}
}
