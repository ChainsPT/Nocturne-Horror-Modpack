package pt.nocturne.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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

	private TensionEngine() {
	}

	public static void tick(Minecraft client) {
		if (client.player == null || client.level == null || client.isPaused()) {
			return;
		}

		var player = client.player;
		var level = client.level;

		int totalLight = level.getMaxLocalRawBrightness(player.blockPosition());
		int blockLight = level.getBrightness(LightLayer.BLOCK, player.blockPosition());

		boolean holdingFlashlightOn = player.getMainHandItem().is(NocturneItems.FLASHLIGHT_ON)
			|| player.getOffhandItem().is(NocturneItems.FLASHLIGHT_ON);
		boolean flashlightFailed = player.getMainHandItem().is(NocturneItems.FLASHLIGHT_DEAD)
			|| player.getOffhandItem().is(NocturneItems.FLASHLIGHT_DEAD);
		boolean holdingLitFlare = player.getMainHandItem().is(NocturneItems.FLARE_LIT)
			|| player.getOffhandItem().is(NocturneItems.FLARE_LIT);

		AABB scanArea = player.getBoundingBox().inflate(28.0);
		List<LivingEntity> hostiles = level.getEntitiesOfClass(
			LivingEntity.class,
			scanArea,
			entity -> entity != player
				&& entity.isAlive()
				&& !entity.getType().getCategory().isFriendly()
		);

		boolean threatClose = false;
		boolean staringAtMonster = false;
		boolean staringAtAnomaly = false;
		Vec3 eyePos = player.getEyePosition();
		Vec3 lookDir = player.getLookAngle().normalize();

		for (LivingEntity hostile : hostiles) {
			double distSq = hostile.distanceToSqr(player);
			if (distSq <= 16.0 * 16.0) {
				threatClose = true;
			}
			Vec3 toMonster = hostile.getEyePosition().subtract(eyePos).normalize();
			if (lookDir.dot(toMonster) > 0.86 && player.hasLineOfSight(hostile)) {
				staringAtMonster = true;
				if (hostile.hasCustomName()) {
					String name = hostile.getCustomName().getString();
					if ("The Watcher".equals(name) || "The Hollow".equals(name)) {
						staringAtAnomaly = true;
					}
				}
			}
		}

		float targetRate = 0.0f;

		if (totalLight <= 3 && !holdingFlashlightOn && !holdingLitFlare) {
			targetRate += 0.0028f;
		} else if (totalLight <= 3 && holdingFlashlightOn) {
			targetRate += 0.0004f;
		}

		if (threatClose) {
			targetRate += 0.0055f;
		}
		if (staringAtMonster) {
			targetRate += 0.0125f;
		}
		if (staringAtAnomaly) {
			targetRate += 0.0100f;
		}
		if (flashlightFailed) {
			targetRate += 0.0180f;
		}

		if (targetRate > 0.0f) {
			tension = Math.clamp(tension + targetRate, 0.0f, 1.0f);
		} else {
			float recovery = (blockLight >= 10 || holdingLitFlare) ? 0.0085f : 0.0035f;
			tension = Math.clamp(tension - recovery, 0.0f, 1.0f);
		}

		float effectivePanic = getEffectiveTension();
		tickHorrorAudio(client, effectivePanic);
	}

	private static void tickHorrorAudio(Minecraft client, float panic) {
		var player = client.player;
		var level = client.level;
		if (player == null || level == null || audioGain <= 0.01f) {
			return;
		}

		// 1. Subtle Visceral Heartbeat (starts at 50% panic, gentle pulse)
		if (heartbeatCooldown > 0) {
			heartbeatCooldown--;
		}
		if (panic >= 0.50f && heartbeatCooldown <= 0) {
			float stress = (panic - 0.50f) / 0.50f;
			float vol = (0.14f + stress * 0.26f) * audioGain;
			float pitch = 0.90f + stress * 0.18f;
			level.playLocalSound(
				player.getX(), player.getY(), player.getZ(),
				NocturneSounds.HEARTBEAT_THUMP, SoundSource.AMBIENT,
				vol, pitch, false
			);
			// 36 ticks (1.8s) -> 18 ticks (0.9s) so beats stay rhythmic, never spammy
			heartbeatCooldown = Math.round(36.0f - stress * 18.0f);
		}

		// 2. Rare Atmospheric Otherworld Drone (only at high panic >= 68%, every 28-45 seconds)
		if (droneCooldown > 0) {
			droneCooldown--;
		}
		if (panic >= 0.68f && droneCooldown <= 0) {
			float vol = (0.12f + (panic - 0.68f) * 0.30f) * audioGain;
			level.playLocalSound(
				player.getX(), player.getY(), player.getZ(),
				NocturneSounds.OTHERWORLD_DRONE, SoundSource.AMBIENT,
				vol, 0.94f + level.getRandom().nextFloat() * 0.10f, false
			);
			droneCooldown = 560 + level.getRandom().nextInt(340);
		}

		// 3. Rare 3D Directional Hallucinations behind the player (panic >= 70%, every 25-45 seconds)
		if (hallucinationCooldown > 0) {
			hallucinationCooldown--;
		}
		if (panic >= 0.70f && hallucinationCooldown <= 0) {
			var rand = level.getRandom();
			Vec3 look = player.getLookAngle();
			Vec3 back = new Vec3(-look.x, 0.0, -look.z);
			if (back.lengthSqr() < 0.001) {
				back = new Vec3(0.0, 0.0, 1.0);
			}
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
