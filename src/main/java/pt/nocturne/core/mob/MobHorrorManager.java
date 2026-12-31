package pt.nocturne.core.mob;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.flashlight.FlashlightManager;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.survival.Tier2GearManager;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class MobHorrorManager {
	private static boolean enabled = true;
	private static int tickCounter = 0;

	// Tracks passive mobs currently cursed as eerie phantom decoys in the fog
	private static final Set<UUID> phantomAnimals = new HashSet<>();
	// Tracks passive mobs currently locked in uncanny collective staring
	private static final Map<UUID, Integer> staringAnimals = new HashMap<>();
	// Tracks hostile mobs temporarily dazzled by direct Tactical Flashlight beam
	private static final Map<UUID, Integer> dazzleCooldown = new HashMap<>();

	private MobHorrorManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(MobHorrorManager::onServerTick);
	}

	public static void setEnabled(boolean value) {
		enabled = value;
	}

	public static boolean isEnabled() {
		return enabled;
	}

	public static String getStatusSummary() {
		return "[MobHorror] Enabled: " + enabled
			+ " | Staring Passive Mobs: " + staringAnimals.size()
			+ " | Fog Phantoms: " + phantomAnimals.size();
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		if (!enabled || tickCounter % 4 != 0) {
			return;
		}

		// Periodic cleanup of maps so memory stays flat
		if (tickCounter % 400 == 0) {
			staringAnimals.clear();
			dazzleCooldown.clear();
			if (phantomAnimals.size() > 64) {
				phantomAnimals.clear();
			}
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) {
				continue;
			}
			tickMobsAroundPlayer(level, player);
		}
	}

	private static void tickMobsAroundPlayer(ServerLevel level, ServerPlayer player) {
		BlockPos playerPos = player.blockPosition();
		int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, playerPos.getX(), playerPos.getZ());
		boolean isNight = level.getMaxLocalRawBrightness(new BlockPos(playerPos.getX(), surfaceY + 4, playerPos.getZ())) <= 8;
		boolean isStorm = level.isRaining();
		boolean darkContext = isNight || isStorm || level.getMaxLocalRawBrightness(playerPos) <= 6;

		boolean flashlightOn = Tier2GearManager.hasActiveFlashlight(player);
		boolean flashlightDead = FlashlightManager.findHandWithItem(player, NocturneItems.FLASHLIGHT_DEAD) != null;
		boolean holdingLitFlare = Tier2GearManager.hasActiveFlare(player);

		Vec3 eyePos = player.getEyePosition();
		Vec3 lookDir = player.getLookAngle().normalize();

		// Ground burning flares act as a crimson deterrent against swarming hostiles
		List<ItemEntity> groundFlares = level.getEntitiesOfClass(
			ItemEntity.class,
			player.getBoundingBox().inflate(28.0),
			e -> e.isAlive() && (e.getItem().is(NocturneItems.FLARE_LIT) || e.getItem().is(NocturneItems.MAGNESIUM_FLARE_LIT))
		);

		List<Mob> nearbyMobs = level.getEntitiesOfClass(
			Mob.class,
			player.getBoundingBox().inflate(26.0),
			m -> m.isAlive()
		);

		for (Mob mob : nearbyMobs) {
			if (isCustomAnomaly(mob)) {
				continue;
			}

			double distSq = mob.distanceToSqr(player);
			if (mob.getType().getCategory().isFriendly()) {
				tickPassiveHorror(level, player, mob, distSq, darkContext, flashlightOn, flashlightDead, eyePos, lookDir);
			} else {
				tickHostileHorror(level, player, mob, distSq, flashlightOn, flashlightDead, holdingLitFlare, groundFlares, eyePos, lookDir);
			}
		}
	}

	private static void tickPassiveHorror(
		ServerLevel level,
		ServerPlayer player,
		Mob mob,
		double distSq,
		boolean darkContext,
		boolean flashlightOn,
		boolean flashlightDead,
		Vec3 eyePos,
		Vec3 lookDir
	) {
		UUID mobId = mob.getUUID();
		double dist = Math.sqrt(distSq);
		var rand = level.getRandom();

		// 1. Sudden blackout terror: nearby animals bolt away in panic when your flashlight shorts out
		if (flashlightDead && dist < 14.0) {
			Vec3 away = mob.position().subtract(player.position());
			away = new Vec3(away.x, 0.0, away.z);
			if (away.lengthSqr() > 0.01) {
				away = away.normalize();
				mob.getNavigation().moveTo(mob.getX() + away.x * 10.0, mob.getY(), mob.getZ() + away.z * 10.0, 1.35);
			}
			staringAnimals.remove(mobId);
			return;
		}

		// 2. Shadow-Touched Phantom Decoy: a motionless smoking animal in the mist that dissolves into smoke if approached!
		if (phantomAnimals.contains(mobId)) {
			mob.getNavigation().stop();
			mob.setSilent(true);
			facePlayer(mob, player);
			level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + 0.65, mob.getZ(), 2, 0.25, 0.35, 0.25, 0.008);

			Vec3 toMob = mob.getEyePosition().subtract(eyePos).normalize();
			boolean caughtInBeam = flashlightOn && lookDir.dot(toMob) > 0.92 && dist < 15.0 && player.hasLineOfSight(mob);

			if (dist < 4.2 || (caughtInBeam && rand.nextFloat() < 0.14f)) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 0.7, mob.getZ(), 18, 0.35, 0.55, 0.35, 0.025);
				level.playSound(
					null, mob.getX(), mob.getY() + 0.8, mob.getZ(),
					NocturneSounds.HALLUCINATION_WHISPER, SoundSource.AMBIENT,
					0.32f, 0.80f + rand.nextFloat() * 0.25f
				);
				phantomAnimals.remove(mobId);
				mob.discard();
			}
			return;
		}

		// 3. Uncanny Collective Gaze ("The Silent Stare"):
		// Animals and villagers in fog/night/darkness abruptly freeze, go dead silent, and stare straight at you!
		int stareLeft = staringAnimals.getOrDefault(mobId, 0);
		if (stareLeft > 0) {
			mob.getNavigation().stop();
			mob.setSilent(true);
			facePlayer(mob, player);

			if (darkContext && tickCounter % 12 == 0) {
				level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + 0.5, mob.getZ(), 1, 0.18, 0.25, 0.18, 0.004);
			}

			if (stareLeft <= 4 || dist > 20.0) {
				staringAnimals.remove(mobId);
				mob.setSilent(false);
			} else {
				staringAnimals.put(mobId, stareLeft - 4);
			}
			return;
		}

		// Chance to enter Uncanny Stare when player enters their sightline
		if (dist >= 4.0 && dist <= 17.0 && player.hasLineOfSight(mob)) {
			float stareChance = darkContext ? 0.085f : 0.025f;
			if (rand.nextFloat() < stareChance) {
				// Rare 6% chance at night/fog for an unowned passive animal far enough away to be a Phantom Decoy
				if (darkContext && dist >= 10.5 && !mob.hasCustomName() && rand.nextFloat() < 0.06f && phantomAnimals.size() < 4) {
					phantomAnimals.add(mobId);
				} else {
					staringAnimals.put(mobId, 50 + rand.nextInt(70));
				}
			}
		}
	}

	private static void tickHostileHorror(
		ServerLevel level,
		ServerPlayer player,
		Mob mob,
		double distSq,
		boolean flashlightOn,
		boolean flashlightDead,
		boolean holdingLitFlare,
		List<ItemEntity> groundFlares,
		Vec3 eyePos,
		Vec3 lookDir
	) {
		double dist = Math.sqrt(distSq);
		int mobLight = level.getMaxLocalRawBrightness(mob.blockPosition());
		var rand = level.getRandom();

		// 1. Dark Stalker Aura: monsters lurking in darkness emit creeping smoke & go eerily quiet until close
		if (mobLight <= 5) {
			if (tickCounter % 12 == 0) {
				level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + 1.0, mob.getZ(), 1, 0.25, 0.65, 0.25, 0.006);
			}
			// Silent stalking beyond 7 blocks makes Pocket Radio essential!
			mob.setSilent(dist > 7.5);
		} else {
			mob.setSilent(false);
		}

		// 2. Red Flare Deterrent: burning flares on the ground or held close push back regular hostiles
		boolean repelledByFlare = false;
		Vec3 repelFrom = null;
		if (holdingLitFlare && dist < 6.0) {
			repelledByFlare = true;
			repelFrom = player.position();
		} else {
			for (ItemEntity flare : groundFlares) {
				if (mob.distanceToSqr(flare) < 5.5 * 5.5) {
					repelledByFlare = true;
					repelFrom = flare.position();
					break;
				}
			}
		}

		if (repelledByFlare && repelFrom != null) {
			Vec3 away = mob.position().subtract(repelFrom);
			away = new Vec3(away.x, 0.0, away.z);
			if (away.lengthSqr() > 0.01) {
				away = away.normalize();
				mob.getNavigation().moveTo(mob.getX() + away.x * 6.0, mob.getY(), mob.getZ() + away.z * 6.0, 1.15);
			}
			return;
		}

		// 3. Tactical Flashlight Beam Dazzle: shining bright light straight into a close monster's face briefly slows it
		if (flashlightOn && dist < 15.0 && player.hasLineOfSight(mob)) {
			Vec3 toMob = mob.getEyePosition().subtract(eyePos).normalize();
			if (lookDir.dot(toMob) > 0.93) {
				Vec3 vel = mob.getDeltaMovement();
				mob.setDeltaMovement(new Vec3(vel.x * 0.55, vel.y, vel.z * 0.55));
				UUID mobId = mob.getUUID();
				int lastDazzle = dazzleCooldown.getOrDefault(mobId, -999);
				if (tickCounter - lastDazzle > 120 && rand.nextFloat() < 0.25f) {
					dazzleCooldown.put(mobId, tickCounter);
					level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + 1.4, mob.getZ(), 4, 0.2, 0.3, 0.2, 0.01);
				}
				return;
			}
		}

		// 4. Blackout Aggression: if your flashlight dies or you stand in pitch dark, nearby hostiles surge forward!
		if (!player.isCreative() && !player.isSpectator() && dist < 20.0) {
			boolean playerExposedInDark = flashlightDead || (!flashlightOn && !holdingLitFlare && level.getMaxLocalRawBrightness(player.blockPosition()) <= 2);
			if (playerExposedInDark && tickCounter % 12 == 0) {
				mob.setTarget(player);
				mob.getNavigation().moveTo(player.getX(), player.getY(), player.getZ(), flashlightDead ? 1.24 : 1.14);
				if (flashlightDead && rand.nextFloat() < 0.08f) {
					level.playSound(
						null, mob.getX(), mob.getY() + 1.4, mob.getZ(),
						NocturneSounds.HOLLOW_BREATH, SoundSource.HOSTILE,
						0.24f, 0.72f + rand.nextFloat() * 0.20f
					);
				}
			}
		}
	}

	private static boolean isCustomAnomaly(Mob mob) {
		if (!mob.hasCustomName()) {
			return false;
		}
		String name = mob.getCustomName().getString();
		return "The Watcher".equals(name)
			|| "The Hollow".equals(name)
			|| "The Mimic".equals(name)
			|| "Lost Survivor".equals(name)
			|| "The Shade".equals(name)
			|| "The Crawler".equals(name)
			|| "The Bell-Ringer".equals(name)
			|| "The Architect of the Fog".equals(name);
	}

	private static void facePlayer(Mob mob, ServerPlayer player) {
		mob.getLookControl().setLookAt(player.getX(), player.getEyeY(), player.getZ());
		double dx = player.getX() - mob.getX();
		double dz = player.getZ() - mob.getZ();
		float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		mob.setYRot(yaw);
		mob.setYHeadRot(yaw);
	}
}
