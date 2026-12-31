package pt.nocturne.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.event.NocturneSharedState;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;

import java.util.List;

public final class TensionEngine {
	private static float tension = 0.0f;
	private static float debugOverride = -1.0f;
	private static float audioGain = 1.0f;
	private static int heartbeatCooldown = 0;
	private static int hallucinationCooldown = 400;
	private static int droneCooldown = 360;
	private static int lastCalmingPulse = 0;

	private TensionEngine() {
	}

	public static void tick(Minecraft client) {
		if (client.player == null || client.level == null || client.isPaused()) {
			return;
		}

		var player = client.player;
		var level = client.level;

		// Check if player just drank a Calming Elixir
		int pulse = NocturneSharedState.getCalmingPulseCounter();
		if (pulse != lastCalmingPulse) {
			lastCalmingPulse = pulse;
			tension = Math.max(0.0f, tension - 0.55f);
		}

		boolean inSanctuary = NocturneSharedState.isPlayerInSanctuary(player.getUUID());
		boolean hasDawnAmulet = NocturneSharedState.playerHasDawnAmulet(player.getUUID());
		boolean otherworld = NocturneSharedState.isOtherworldActive();
		boolean bloodFog = NocturneSharedState.isBloodFogActive();

		int totalLight = level.getMaxLocalRawBrightness(player.blockPosition());
		int blockLight = level.getBrightness(LightLayer.BLOCK, player.blockPosition());

		boolean holdingFlashlightOn = player.getMainHandItem().is(NocturneItems.FLASHLIGHT_ON)
			|| player.getOffhandItem().is(NocturneItems.FLASHLIGHT_ON)
			|| player.getMainHandItem().is(NocturneItems.MILITARY_FLASHLIGHT_ON)
			|| player.getOffhandItem().is(NocturneItems.MILITARY_FLASHLIGHT_ON);
		boolean flashlightFailed = player.getMainHandItem().is(NocturneItems.FLASHLIGHT_DEAD)
			|| player.getOffhandItem().is(NocturneItems.FLASHLIGHT_DEAD);
		boolean holdingLitFlare = player.getMainHandItem().is(NocturneItems.FLARE_LIT)
			|| player.getOffhandItem().is(NocturneItems.FLARE_LIT)
			|| player.getMainHandItem().is(NocturneItems.MAGNESIUM_FLARE_LIT)
			|| player.getOffhandItem().is(NocturneItems.MAGNESIUM_FLARE_LIT);

		AABB scanArea = player.getBoundingBox().inflate(32.0);
		List<LivingEntity> hostiles = level.getEntitiesOfClass(
			LivingEntity.class,
			scanArea,
			entity -> entity != player
				&& entity.isAlive()
				&& (!entity.getType().getCategory().isFriendly() || isNamedAnomaly(entity))
		);

		boolean threatClose = false;
		boolean bossClose = false;
		boolean staringAtMonster = false;
		boolean staringAtAnomaly = false;
		Vec3 eyePos = player.getEyePosition();
		Vec3 lookDir = player.getLookAngle().normalize();

		for (LivingEntity hostile : hostiles) {
			double distSq = hostile.distanceToSqr(player);
			if (distSq <= 16.0 * 16.0) {
				threatClose = true;
			}
			if (hostile.hasCustomName() && "The Bell-Ringer".equals(hostile.getCustomName().getString()) && distSq <= 32.0 * 32.0) {
				bossClose = true;
			}
			Vec3 toMonster = hostile.getEyePosition().subtract(eyePos).normalize();
			if (lookDir.dot(toMonster) > 0.86 && player.hasLineOfSight(hostile)) {
				staringAtMonster = true;
				if (isNamedAnomaly(hostile)) {
					staringAtAnomaly = true;
				}
			}
		}

		if (inSanctuary) {
			// Powered Sanctuary Generator rapidly calms sanity even during the Otherworld Siren!
			tension = Math.clamp(tension - 0.015f, 0.0f, 1.0f);
		} else {
			float targetRate = 0.0f;

			if (totalLight <= 3 && !holdingFlashlightOn && !holdingLitFlare) {
				targetRate += 0.0028f;
			} else if (totalLight <= 3 && holdingFlashlightOn) {
				targetRate += 0.0004f;
			}

			if (threatClose) targetRate += 0.0055f;
			if (bossClose) targetRate += 0.0085f;
			if (staringAtMonster) targetRate += 0.0125f;
			if (staringAtAnomaly) targetRate += 0.0105f;
			if (flashlightFailed) targetRate += 0.0180f;
			if (NocturneSharedState.isPlayerBleeding(player.getUUID())) targetRate += 0.0095f;

			// Dynamic World Events drive the shader's Otherworld Rust Shift & Sanity atmosphere live!
			if (otherworld && tension < 0.78f) {
				targetRate += 0.0110f;
			} else if (bloodFog && tension < 0.62f) {
				targetRate += 0.0065f;
			}

			if (hasDawnAmulet) {
				targetRate *= 0.40f;
			}
			if (targetRate > 0.0f) {
				tension = Math.clamp(tension + targetRate, 0.0f, 1.0f);
			} else {
				float recovery = (blockLight >= 10 || holdingLitFlare) ? 0.0085f : 0.0035f;
				if (hasDawnAmulet) recovery *= 2.0f;
				float floorVal = otherworld ? 0.72f : (bloodFog ? 0.56f : 0.0f);
				tension = Math.clamp(Math.max(floorVal, tension - recovery), 0.0f, 1.0f);
			}
		}

		float effectivePanic = getEffectiveTension();
		tickHorrorAudio(client, effectivePanic);
	}

	private static boolean isNamedAnomaly(LivingEntity e) {
		if (!e.hasCustomName()) return false;
		String name = e.getCustomName().getString();
		return "The Watcher".equals(name)
			|| "The Hollow".equals(name)
			|| "The Mimic".equals(name)
			|| "The Shade".equals(name)
			|| "The Crawler".equals(name)
			|| "The Bell-Ringer".equals(name)
			|| "The Architect of the Fog".equals(name);
	}

	private static void tickHorrorAudio(Minecraft client, float panic) {
		var player = client.player;
		var level = client.level;
		if (player == null || level == null || audioGain <= 0.01f) {
			return;
		}

		if (heartbeatCooldown > 0) heartbeatCooldown--;
		if (panic >= 0.50f && heartbeatCooldown <= 0) {
			float stress = (panic - 0.50f) / 0.50f;
			float vol = (0.14f + stress * 0.26f) * audioGain;
			float pitch = 0.90f + stress * 0.18f;
			level.playLocalSound(
				player.getX(), player.getY(), player.getZ(),
				NocturneSounds.HEARTBEAT_THUMP, SoundSource.AMBIENT,
				vol, pitch, false
			);
			heartbeatCooldown = Math.round(36.0f - stress * 18.0f);
		}

		if (droneCooldown > 0) droneCooldown--;
		if (panic >= 0.68f && droneCooldown <= 0) {
			float vol = (0.12f + (panic - 0.68f) * 0.30f) * audioGain;
			level.playLocalSound(
				player.getX(), player.getY(), player.getZ(),
				NocturneSounds.OTHERWORLD_DRONE, SoundSource.AMBIENT,
				vol, 0.94f + level.getRandom().nextFloat() * 0.10f, false
			);
			droneCooldown = 560 + level.getRandom().nextInt(340);
		}

		if (hallucinationCooldown > 0) hallucinationCooldown--;
		if (panic >= 0.70f && hallucinationCooldown <= 0) {
			var rand = level.getRandom();
			Vec3 look = player.getLookAngle();
			Vec3 back = new Vec3(-look.x, 0.0, -look.z);
			if (back.lengthSqr() < 0.001) back = new Vec3(0.0, 0.0, 1.0);
			back = back.normalize();
			Vec3 side = new Vec3(-back.z, 0.0, back.x).scale((rand.nextDouble() - 0.5) * 4.5);
			double dist = 4.0 + rand.nextDouble() * 3.5;
			double sx = player.getX() + back.x * dist + side.x;
			double sy = player.getY() + 0.6;
			double sz = player.getZ() + back.z * dist + side.z;

			int choice = rand.nextInt(4);
			SoundEvent phantomSound;
			float pitch;
			if (choice == 0 || choice == 1) {
				phantomSound = NocturneSounds.HALLUCINATION_WHISPER;
				pitch = 0.88f + rand.nextFloat() * 0.20f;
			} else if (choice == 2) {
				phantomSound = SoundEvents.WOODEN_DOOR_OPEN;
				pitch = 0.52f + rand.nextFloat() * 0.14f;
			} else {
				phantomSound = NocturneSounds.HOLLOW_BREATH;
				pitch = 0.80f + rand.nextFloat() * 0.16f;
			}

			level.playLocalSound(sx, sy, sz, phantomSound, SoundSource.AMBIENT, 0.28f * audioGain, pitch, false);
			hallucinationCooldown = 500 + rand.nextInt(400);
		}
	}

	public static float getEffectiveTension() {
		return debugOverride >= 0.0f ? debugOverride : tension;
	}

	public static void setDebugOverride(float value) {
		debugOverride = Math.clamp(value, 0.0f, 1.0f);
	}

	public static void clearDebugOverride() {
		debugOverride = -1.0f;
	}

	public static void setAudioGain(float value) {
		audioGain = Math.clamp(value, 0.0f, 1.0f);
	}

	public static float getAudioGain() {
		return audioGain;
	}
}
