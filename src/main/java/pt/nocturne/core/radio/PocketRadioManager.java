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
	private static final double BOSS_RANGE = 48.0;
	private static final Map<UUID, Integer> nextBurstTick = new HashMap<>();
	private static final Map<UUID, Float> lastIntensity = new HashMap<>();
	private static int serverTicks = 0;

	private PocketRadioManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PocketRadioManager::onServerTick);
	}

	public static boolean isRadioLoud(ServerPlayer player) {
		return hasActiveRadio(player) && lastIntensity.getOrDefault(player.getUUID(), 0.0f) >= 0.25f;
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

			AABB bossScan = player.getBoundingBox().inflate(BOSS_RANGE);
			List<LivingEntity> threats = player.level().getEntitiesOfClass(
				LivingEntity.class,
				bossScan,
				entity -> entity != player && entity.isAlive()
					&& (!entity.getType().getCategory().isFriendly()
					|| (entity.hasCustomName() && "The Bell-Ringer".equals(entity.getCustomName().getString())))
			);

			double nearestDist = MAX_RANGE;
			boolean bossDetected = false;
			for (LivingEntity threat : threats) {
				double d = Math.sqrt(threat.distanceToSqr(player));
				boolean isBoss = threat.hasCustomName() && "The Bell-Ringer".equals(threat.getCustomName().getString());
				if (isBoss && d <= BOSS_RANGE) {
					bossDetected = true;
					double scaled = d * (MAX_RANGE / BOSS_RANGE);
					if (scaled < nearestDist) nearestDist = scaled;
				} else if (d <= MAX_RANGE && d < nearestDist) {
					nearestDist = d;
				}
			}

			if (nearestDist >= MAX_RANGE && !bossDetected) {
				lastIntensity.put(id, 0.0f);
				nextBurstTick.put(id, serverTicks + 12);
				continue;
			}

			float intensity = (float) Math.clamp(1.0 - (nearestDist / MAX_RANGE), 0.10, 1.0);
			lastIntensity.put(id, intensity);
			var rand = player.getRandom();

			SoundEvent staticSound = (intensity >= 0.55f || bossDetected)
				? NocturneSounds.RADIO_STATIC_HIGH
				: NocturneSounds.RADIO_STATIC_LOW;
			float vol = 0.16f + intensity * 0.36f;
			float pitch = bossDetected ? 0.76f : (0.90f + rand.nextFloat() * 0.20f);

			player.level().playSound(
				null, player.getX(), player.getY(), player.getZ(),
				staticSound, SoundSource.PLAYERS,
				vol, pitch
			);

			boolean holdingRadio = player.getMainHandItem().is(NocturneItems.POCKET_RADIO_ON)
				|| player.getOffhandItem().is(NocturneItems.POCKET_RADIO_ON);
			if (holdingRadio) {
				String signal = bossDetected ? "[Radio] ### HEAVY BELL INTERFERENCE! ###"
					: intensity > 0.70f ? "[Radio] ### KSSSHHH-CRK ### (DANGER!)"
					: intensity > 0.38f ? "[Radio] ..ksshh..crk.. (Nearby)"
					: "[Radio] ...faint static...";
				player.sendSystemMessage(Component.literal(signal), true);
			}

			int delay = Math.round(24.0f - intensity * 12.0f) + rand.nextInt(5);
			nextBurstTick.put(id, serverTicks + Math.max(9, delay));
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
