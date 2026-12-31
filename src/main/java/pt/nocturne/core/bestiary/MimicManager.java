package pt.nocturne.core.bestiary;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.flashlight.FlashlightManager;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.survival.SanctuaryManager;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class MimicManager {
	public static final String DISGUISE_NAME = "Lost Survivor";
	public static final String TRUE_NAME = "The Mimic";

	private static final class MimicTracker {
		UUID entityId;
		boolean revealed = false;
		boolean seenByPlayer = false;
		int ageTicks = 0;
		int burnTicks = 0;

		MimicTracker(UUID entityId) {
			this.entityId = entityId;
		}
	}

	private static final Map<UUID, MimicTracker> activeByPlayer = new HashMap<>();
	private static final Map<UUID, Integer> cooldownByPlayer = new HashMap<>();
	private static int tickCounter = 0;

	private MimicManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(MimicManager::onServerTick);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) continue;
			UUID pid = player.getUUID();
			int cd = cooldownByPlayer.getOrDefault(pid, 1600);
			if (cd > 0) cooldownByPlayer.put(pid, cd - 1);

			MimicTracker tr = activeByPlayer.get(pid);
			if (tr != null) {
				Entity e = level.getEntity(tr.entityId);
				if (!(e instanceof Mob mob) || !mob.isAlive()) {
					activeByPlayer.remove(pid);
					cooldownByPlayer.put(pid, 2400 + level.getRandom().nextInt(1800));
					continue;
				}
				tickMimic(level, player, mob, tr);
			} else if (cd <= 0 && tickCounter % 80 == 0) {
				tryNaturalSpawn(level, player);
			}
		}
	}

	private static void tryNaturalSpawn(ServerLevel level, ServerPlayer player) {
		if (player.isCreative() || player.isSpectator() || SanctuaryManager.isPosInSanctuary(player.blockPosition())) return;
		int light = level.getMaxLocalRawBrightness(player.blockPosition());
		if (light <= 7 || level.isRaining()) {
			if (level.getRandom().nextFloat() < 0.25f) {
				spawnMimicNearPlayer(level, player, true);
			}
		}
	}

	public static Mob spawnMimicNearPlayer(ServerLevel level, ServerPlayer player, boolean ahead) {
		clearPlayerMimic(level, player);
		BlockPos spot = findSpawnSpot(level, player, ahead, 15.0, 22.0);
		if (spot == null) return null;

		Mob disguise = createById(level, "villager", "wandering_trader", "zombie");
		if (disguise == null) return null;

		disguise.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
		disguise.setSilent(true);
		disguise.setPersistenceRequired();
		disguise.setCustomName(Component.literal(DISGUISE_NAME));
		disguise.setCustomNameVisible(false);
		level.addFreshEntity(disguise);

		activeByPlayer.put(player.getUUID(), new MimicTracker(disguise.getUUID()));
		return disguise;
	}

	public static boolean forceReveal(ServerLevel level, ServerPlayer player) {
		MimicTracker tr = activeByPlayer.get(player.getUUID());
		if (tr == null) return false;
		Entity e = level.getEntity(tr.entityId);
		if (e instanceof Mob mob && !tr.revealed) {
			revealMimic(level, player, mob, tr);
			return true;
		}
		return false;
	}

	public static void clearPlayerMimic(ServerLevel level, ServerPlayer player) {
		MimicTracker tr = activeByPlayer.remove(player.getUUID());
		if (tr != null) {
			Entity e = level.getEntity(tr.entityId);
			if (e != null) e.discard();
		}
	}

	public static String getStatus(ServerLevel level, ServerPlayer player) {
		MimicTracker tr = activeByPlayer.get(player.getUUID());
		if (tr == null) return "[Mimic] No active Mimic nearby.";
		Entity e = level.getEntity(tr.entityId);
		if (e == null) return "[Mimic] Inactive.";
		int d = (int) Math.round(Math.sqrt(e.distanceToSqr(player)));
		return "[Mimic] State: " + (tr.revealed ? "REVEALED (Hunting)" : "DISGUISED (Lost Survivor)") + " | Distance: " + d + "m";
	}

	private static void tickMimic(ServerLevel level, ServerPlayer player, Mob mob, MimicTracker tr) {
		tr.ageTicks++;
		double dist = Math.sqrt(mob.distanceToSqr(player));
		if (dist > 48.0 || tr.ageTicks > 2800) {
			mob.discard();
			activeByPlayer.remove(player.getUUID());
			return;
		}

		Vec3 eyePos = player.getEyePosition();
		Vec3 lookDir = player.getLookAngle().normalize();
		Vec3 toMob = mob.getEyePosition().subtract(eyePos).normalize();
		double dot = lookDir.dot(toMob);
		boolean hasLos = player.hasLineOfSight(mob);

		if (!tr.revealed) {
			// Disguised as a motionless pale Lost Survivor staring through the fog!
			mob.getNavigation().stop();
			mob.getLookControl().setLookAt(player.getX(), player.getEyeY(), player.getZ());

			if (tr.ageTicks % 65 == 0 && dist < 24.0) {
				level.playSound(
					null, mob.getX(), mob.getY() + 1.5, mob.getZ(),
					NocturneSounds.HALLUCINATION_WHISPER, SoundSource.HOSTILE,
					0.38f, 0.85f + level.getRandom().nextFloat() * 0.2f
				);
			}

			if (dot > 0.86 && hasLos && dist < 22.0) {
				tr.seenByPlayer = true;
			}

			// Trigger reveal if player gets too close OR looks away after spotting it!
			boolean turnedBack = tr.seenByPlayer && dot < 0.20 && dist < 16.0;
			if (dist < 6.8 || turnedBack) {
				revealMimic(level, player, mob, tr);
			}
			return;
		}

		// REVEALED STATE: Relentless fast stalker unless driven back by Red Flare or sustained Flashlight beam!
		if (tickCounter % 5 == 0) {
			level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + 1.0, mob.getZ(), 2, 0.25, 0.65, 0.25, 0.01);
		}

		boolean flashOn = FlashlightManager.findHandWithItem(player, NocturneItems.FLASHLIGHT_ON) != null;
		boolean holdingFlare = FlashlightManager.findHandWithItem(player, NocturneItems.FLARE_LIT) != null;
		boolean nearGroundFlare = !level.getEntitiesOfClass(
			ItemEntity.class, mob.getBoundingBox().inflate(7.5),
			i -> i.isAlive() && i.getItem().is(NocturneItems.FLARE_LIT)
		).isEmpty();

		boolean hitByBeam = flashOn && hasLos && dot > 0.90 && dist < 20.0;
		if (hitByBeam || nearGroundFlare || (holdingFlare && dist < 7.0)) {
			tr.burnTicks += nearGroundFlare ? 4 : 2;
			Vec3 away = mob.position().subtract(player.position());
			away = new Vec3(away.x, 0.0, away.z);
			if (away.lengthSqr() > 0.01) {
				away = away.normalize();
				mob.getNavigation().moveTo(mob.getX() + away.x * 7.0, mob.getY(), mob.getZ() + away.z * 7.0, 1.25);
			}
			if (tr.burnTicks >= 55) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 1.0, mob.getZ(), 20, 0.4, 0.8, 0.4, 0.03);
				level.playSound(null, mob.getX(), mob.getY() + 1.2, mob.getZ(), NocturneSounds.WATCHER_VANISH, SoundSource.HOSTILE, 0.7f, 0.8f);
				mob.discard();
				activeByPlayer.remove(player.getUUID());
			}
			return;
		}

		if (!player.isCreative() && !player.isSpectator() && tickCounter % 8 == 0) {
			mob.setTarget(player);
			mob.getNavigation().moveTo(player.getX(), player.getY(), player.getZ(), 1.32);
		}
	}

	private static void revealMimic(ServerLevel level, ServerPlayer player, Mob oldDisguise, MimicTracker tr) {
		Vec3 pos = oldDisguise.position();
		oldDisguise.discard();

		Mob trueForm = createById(level, "vindicator", "enderman", "stray", "zombie");
		if (trueForm == null) return;

		trueForm.setPos(pos.x, pos.y, pos.z);
		trueForm.setSilent(true);
		trueForm.setPersistenceRequired();
		trueForm.setCustomName(Component.literal(TRUE_NAME));
		trueForm.setCustomNameVisible(false);
		if (!player.isCreative() && !player.isSpectator()) {
			trueForm.setTarget(player);
		}
		level.addFreshEntity(trueForm);

		level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1.1, pos.z, 26, 0.45, 0.85, 0.45, 0.04);
		level.playSound(null, pos.x, pos.y + 1.4, pos.z, NocturneSounds.MIMIC_LAUGH, SoundSource.HOSTILE, 0.90f, 0.95f);
		player.sendSystemMessage(Component.literal("[Nocturne] That wasn't a survivor..."), true);

		tr.entityId = trueForm.getUUID();
		tr.revealed = true;
	}

	static Mob createById(ServerLevel level, String... ids) {
		for (String id : ids) {
			Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.fromNamespaceAndPath("minecraft", id));
			if (opt.isPresent()) {
				Entity created = opt.get().create(level, EntitySpawnReason.EVENT);
				if (created instanceof Mob m) return m;
			}
		}
		return null;
	}

	static BlockPos findSpawnSpot(ServerLevel level, ServerPlayer player, boolean ahead, double minDist, double maxDist) {
		Vec3 look = player.getLookAngle();
		Vec3 fwd = new Vec3(look.x, 0.0, look.z);
		if (fwd.lengthSqr() < 0.001) fwd = new Vec3(0.0, 0.0, 1.0);
		fwd = fwd.normalize();
		double baseAng = Math.atan2(fwd.z, fwd.x);
		var rand = level.getRandom();

		for (int i = 0; i < 16; i++) {
			double off = ahead ? (rand.nextDouble() - 0.5) * 0.70 : rand.nextDouble() * Math.PI * 2.0;
			double d = minDist + rand.nextDouble() * (maxDist - minDist);
			int tx = (int) Math.floor(player.getX() + Math.cos(baseAng + off) * d);
			int tz = (int) Math.floor(player.getZ() + Math.sin(baseAng + off) * d);
			int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
			BlockPos p = new BlockPos(tx, sy, tz);
			if (Math.abs(sy - player.blockPosition().getY()) <= 12
				&& !level.getBlockState(p.below()).isAir()
				&& level.getFluidState(p.below()).isEmpty()
				&& level.getBlockState(p).isAir()
				&& level.getBlockState(p.above()).isAir()) {
				return p;
			}
		}
		return null;
	}
}
