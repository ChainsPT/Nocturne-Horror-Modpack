package pt.nocturne.core.event;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import pt.nocturne.core.bestiary.ShadeManager;
import pt.nocturne.core.flashlight.FlashlightManager;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.survival.SanctuaryManager;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class OtherworldEventManager {
	public enum EventMode {
		NONE,
		OTHERWORLD_SIREN,
		BLOOD_FOG
	}

	private static EventMode currentEvent = EventMode.NONE;
	private static int eventTicksRemaining = 0;
	private static int naturalEventCooldown = 7200; // ~6 minutes grace period on new world
	private static int tickCounter = 0;
	private static final Map<UUID, Integer> sleepCheckCooldown = new HashMap<>();

	private OtherworldEventManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(OtherworldEventManager::onServerTick);
	}

	private static void applyStormWeather(MinecraftServer server, ServerLevel level, int durationTicks, boolean thunder) {
		// 1. Try executing the server weather command silently (works across all 26.x versions)
		try {
			var source = server.createCommandSourceStack().withSuppressedOutput();
			String cmd = (thunder ? "weather thunder " : "weather rain ") + Math.max(10, durationTicks / 20) + "s";
			server.getCommands().performPrefixedCommand(source, cmd);
			return;
		} catch (Throwable ignored) {
		}

		// 2. Fallback: reflectively update level WeatherData / ServerLevelData if available
		try {
			Object target = level.getLevelData();
			try {
				Method getWeather = level.getClass().getMethod("getWeatherData");
				Object wd = getWeather.invoke(level);
				if (wd != null) target = wd;
			} catch (Throwable ignored) {
			}
			invokeIfPresent(target, "setClearWeatherTime", int.class, 0);
			invokeIfPresent(target, "setRainTime", int.class, durationTicks);
			invokeIfPresent(target, "setThunderTime", int.class, durationTicks);
			invokeIfPresent(target, "setRaining", boolean.class, true);
			invokeIfPresent(target, "setThundering", boolean.class, thunder);
		} catch (Throwable ignored) {
		}
	}

	private static void invokeIfPresent(Object target, String methodName, Class<?> paramType, Object arg) {
		try {
			Method m = target.getClass().getMethod(methodName, paramType);
			m.invoke(target, arg);
		} catch (Throwable ignored) {
		}
	}

	public static void startOtherworldSiren(MinecraftServer server, int durationSeconds) {
		currentEvent = EventMode.OTHERWORLD_SIREN;
		eventTicksRemaining = durationSeconds * 20;
		NocturneSharedState.setOtherworldActive(true);
		NocturneSharedState.setBloodFogActive(false);

		boolean weatherApplied = false;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) continue;
			if (!weatherApplied && level.dimension() == Level.OVERWORLD) {
				applyStormWeather(server, level, eventTicksRemaining, true);
				weatherApplied = true;
			}
			level.playSound(
				null, player.getX(), player.getY() + 6.0, player.getZ(),
				NocturneSounds.OTHERWORLD_SIREN, SoundSource.AMBIENT,
				1.0f, 0.96f
			);
			player.sendSystemMessage(
				Component.literal("[OTHERWORLD] An air-raid siren echoes across the valley... The sky turns to rust. Find a Sanctuary Generator!"),
				false
			);
		}
	}

	public static void startBloodFog(MinecraftServer server, int durationSeconds) {
		currentEvent = EventMode.BLOOD_FOG;
		eventTicksRemaining = durationSeconds * 20;
		NocturneSharedState.setOtherworldActive(false);
		NocturneSharedState.setBloodFogActive(true);

		boolean weatherApplied = false;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) continue;
			if (!weatherApplied && level.dimension() == Level.OVERWORLD) {
				applyStormWeather(server, level, eventTicksRemaining, false);
				weatherApplied = true;
			}
			level.playSound(
				null, player.getX(), player.getY(), player.getZ(),
				NocturneSounds.OTHERWORLD_DRONE, SoundSource.AMBIENT,
				0.65f, 0.78f
			);
			player.sendSystemMessage(
				Component.literal("[BLOOD FOG] Crimson mist rolls across the hills... Visibility collapses and predators grow bold."),
				false
			);
		}
	}

	public static void triggerNightmareAmbush(ServerLevel level, ServerPlayer player) {
		if (player.isSleeping()) {
			player.stopSleeping();
		}
		InteractionHand flashHand = FlashlightManager.findHandWithItem(player, NocturneItems.FLASHLIGHT_ON);
		if (flashHand != null) {
			FlashlightManager.triggerFailure(player, flashHand, 65);
		}
		level.playSound(
			null, player.getX(), player.getY() + 1.0, player.getZ(),
			NocturneSounds.HALLUCINATION_WHISPER, SoundSource.AMBIENT,
			0.85f, 0.72f
		);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 1.0, player.getZ(), 18, 1.5, 0.8, 1.5, 0.02);
		ShadeManager.spawnShadeNearPlayer(level, player, true);
		player.sendSystemMessage(
			Component.literal("[Nightmare] You jolt awake in a cold sweat — something followed you into the dark!"),
			false
		);
	}

	public static void stopCurrentEvent(MinecraftServer server) {
		currentEvent = EventMode.NONE;
		eventTicksRemaining = 0;
		NocturneSharedState.setOtherworldActive(false);
		NocturneSharedState.setBloodFogActive(false);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			player.sendSystemMessage(Component.literal("[Nocturne] The siren fades. The valley falls uneasily quiet again."), false);
		}
	}

	public static String getStatusText() {
		if (currentEvent == EventMode.NONE) {
			return "[Events] Active Event: NONE (Next natural roll in " + (naturalEventCooldown / 20) + "s)";
		}
		return "[Events] Active Event: " + currentEvent + " | Time Remaining: " + (eventTicksRemaining / 20) + "s";
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;

		if (currentEvent != EventMode.NONE) {
			eventTicksRemaining--;
			if (eventTicksRemaining <= 0) {
				stopCurrentEvent(server);
				naturalEventCooldown = 14000;
				return;
			}

			if (tickCounter % 6 == 0) {
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					if (!(player.level() instanceof ServerLevel level)) continue;
					if (currentEvent == EventMode.OTHERWORLD_SIREN) {
						level.sendParticles(ParticleTypes.ASH, player.getX(), player.getY() + 3.0, player.getZ(), 10, 6.0, 2.5, 6.0, 0.01);
						if (tickCounter % 24 == 0) {
							level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 2.0, player.getZ(), 2, 5.0, 2.0, 5.0, 0.005);
						}
					} else {
						level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 1.5, player.getZ(), 6, 6.0, 1.8, 6.0, 0.008);
					}
				}
			}
		} else {
			if (naturalEventCooldown > 0) {
				naturalEventCooldown--;
			} else if (tickCounter % 200 == 0 && !server.getPlayerList().getPlayers().isEmpty()) {
				ServerPlayer sample = server.getPlayerList().getPlayers().get(0);
				if (sample.level() instanceof ServerLevel lvl && lvl.dimension() == Level.OVERWORLD) {
					float roll = lvl.getRandom().nextFloat();
					if (roll < 0.08f) {
						startOtherworldSiren(server, 150);
					} else if (roll < 0.16f) {
						startBloodFog(server, 130);
					} else {
						naturalEventCooldown = 2400;
					}
				}
			}
		}

		if (tickCounter % 20 == 0) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!(player.level() instanceof ServerLevel level)) continue;
				UUID pid = player.getUUID();
				int scd = sleepCheckCooldown.getOrDefault(pid, 0);
				if (scd > 0) {
					sleepCheckCooldown.put(pid, scd - 20);
					continue;
				}
				if (player.isSleeping() && !SanctuaryManager.isPosInSanctuary(player.blockPosition())) {
					boolean riskyNight = currentEvent != EventMode.NONE || level.isRaining();
					float chance = (currentEvent != EventMode.NONE) ? 0.85f : (riskyNight ? 0.35f : 0.10f);
					if (level.getRandom().nextFloat() < chance) {
						sleepCheckCooldown.put(pid, 1200);
						triggerNightmareAmbush(level, player);
					}
				}
			}
		}
	}
}
