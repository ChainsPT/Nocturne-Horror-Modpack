package pt.nocturne.core.campaign;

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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.bestiary.CrawlerManager;
import pt.nocturne.core.bestiary.ShadeManager;
import pt.nocturne.core.event.NocturneSharedState;
import pt.nocturne.core.event.OtherworldEventManager;
import pt.nocturne.core.flashlight.FlashlightManager;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.survival.SanctuaryManager;
import pt.nocturne.core.survival.Tier2GearManager;

import java.util.Optional;
import java.util.UUID;

public final class FinalBossManager {
	public static final String FINAL_BOSS_NAME = "The Architect of the Fog";

	private static UUID activeBossId = null;
	private static int phase = 1;
	private static int tickCounter = 0;
	private static int roarCooldown = 40;
	private static int empCooldown = 160;
	private static int minionCooldown = 260;

	private FinalBossManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(FinalBossManager::onServerTick);
	}

	public static boolean isBossActive() {
		return activeBossId != null;
	}

	public static int getBossHealthPercent(ServerLevel level) {
		if (activeBossId == null) return 0;
		Entity e = level.getEntity(activeBossId);
		if (e instanceof Mob boss && boss.isAlive()) {
			return Math.clamp(Math.round((boss.getHealth() / Math.max(1.0f, boss.getMaxHealth())) * 100.0f), 0, 100);
		}
		return 0;
	}

	public static Mob spawnFinalBoss(ServerLevel level, ServerPlayer player, BlockPos nearPos) {
		clearBoss(level);

		Vec3 look = player.getLookAngle();
		Vec3 fwd = new Vec3(look.x, 0.0, look.z);
		if (fwd.lengthSqr() < 0.001) fwd = new Vec3(0.0, 0.0, 1.0);
		fwd = fwd.normalize();

		int tx = (nearPos != null ? nearPos.getX() : (int) player.getX()) + (int) Math.round(fwd.x * 16.0);
		int tz = (nearPos != null ? nearPos.getZ() : (int) player.getZ()) + (int) Math.round(fwd.z * 16.0);
		int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
		BlockPos spawnPos = new BlockPos(tx, sy, tz);

		Mob boss = createBossMob(level);
		if (boss == null) return null;

		boss.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
		boss.setPersistenceRequired();
		boss.setCustomName(Component.literal(FINAL_BOSS_NAME));
		boss.setCustomNameVisible(true);
		level.addFreshEntity(boss);

		activeBossId = boss.getUUID();
		phase = 1;
		roarCooldown = 80;
		empCooldown = 180;
		minionCooldown = 260;
		NocturneSharedState.setFinalBossActive(true);

		level.sendParticles(ParticleTypes.LARGE_SMOKE, boss.getX(), boss.getY() + 1.8, boss.getZ(), 50, 1.0, 1.8, 1.0, 0.05);
		level.sendParticles(ParticleTypes.SOUL, boss.getX(), boss.getY() + 2.0, boss.getZ(), 32, 0.8, 1.5, 0.8, 0.04);
		level.playSound(null, boss.getX(), boss.getY() + 2.0, boss.getZ(), NocturneSounds.BOSS_ROAR, SoundSource.HOSTILE, 1.45f, 0.82f);

		return boss;
	}

	public static void clearBoss(ServerLevel level) {
		if (activeBossId != null) {
			Entity e = level.getEntity(activeBossId);
			if (e != null) e.discard();
			activeBossId = null;
		}
		NocturneSharedState.setFinalBossActive(false);
	}

	public static String getStatusText(ServerLevel level) {
		if (activeBossId == null) {
			return "[Final Boss] The Architect of the Fog is dormant.";
		}
		int pct = getBossHealthPercent(level);
		return "[Final Boss] " + FINAL_BOSS_NAME + " | Phase " + phase + "/3 | Health: " + pct + "%";
	}

	private static Mob createBossMob(ServerLevel level) {
		String[] ids = {"warden", "ravager", "wither_skeleton"};
		for (String id : ids) {
			Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.fromNamespaceAndPath("minecraft", id));
			if (opt.isPresent()) {
				Entity created = opt.get().create(level, EntitySpawnReason.EVENT);
				if (created instanceof Mob m) return m;
			}
		}
		return null;
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		if (activeBossId == null) return;

		ServerLevel bossLevel = null;
		Mob boss = null;
		for (ServerLevel lvl : server.getAllLevels()) {
			Entity e = lvl.getEntity(activeBossId);
			if (e instanceof Mob m) {
				bossLevel = lvl;
				boss = m;
				break;
			}
		}

		if (boss == null || !boss.isAlive()) {
			// Defeated in combat!
			if (bossLevel != null && boss != null) {
				onBossDefeated(server, bossLevel, boss.position());
			} else {
				activeBossId = null;
				NocturneSharedState.setFinalBossActive(false);
			}
			return;
		}

		// Update Phase transitions
		float hpRatio = boss.getHealth() / Math.max(1.0f, boss.getMaxHealth());
		int newPhase = (hpRatio <= 0.30f) ? 3 : (hpRatio <= 0.65f ? 2 : 1);
		if (newPhase > phase) {
			phase = newPhase;
			bossLevel.playSound(null, boss.getX(), boss.getY() + 2.0, boss.getZ(), NocturneSounds.BOSS_ROAR, SoundSource.HOSTILE, 1.45f, phase == 3 ? 0.68f : 0.78f);
			for (ServerPlayer p : bossLevel.players()) {
				String msg = (phase == 2)
					? "[THE ARCHITECT — PHASE II] The fog condenses violently! EMP Blackout waves incoming!"
					: "[THE ARCHITECT — FINAL PHASE] The Architect fractures! Focus Red Flares & Flashlight beam to banish it!";
				p.sendSystemMessage(Component.literal(msg), false);
			}
		}

		// Dark Abyssal Aura Particles
		if (tickCounter % 4 == 0) {
			bossLevel.sendParticles(ParticleTypes.LARGE_SMOKE, boss.getX(), boss.getY() + 1.6, boss.getZ(), 3, 0.7, 1.2, 0.7, 0.02);
			bossLevel.sendParticles(ParticleTypes.SOUL, boss.getX(), boss.getY() + 2.1, boss.getZ(), 2, 0.5, 0.8, 0.5, 0.015);
		}

		roarCooldown--;
		empCooldown--;
		minionCooldown--;

		ServerPlayer nearest = null;
		double bestDistSq = Double.MAX_VALUE;
		for (ServerPlayer p : bossLevel.players()) {
			double dSq = boss.distanceToSqr(p);
			if (dSq < bestDistSq) {
				bestDistSq = dSq;
				nearest = p;
			}
		}
		if (nearest == null) return;
		double dist = Math.sqrt(bestDistSq);

		// Periodic Abyssal Roar
		if (roarCooldown <= 0 && dist < 56.0) {
			bossLevel.playSound(null, boss.getX(), boss.getY() + 2.0, boss.getZ(), NocturneSounds.BOSS_ROAR, SoundSource.HOSTILE, 1.25f, 0.75f + bossLevel.getRandom().nextFloat() * 0.14f);
			roarCooldown = 190 + bossLevel.getRandom().nextInt(90);
		}

		// Phase 2 & 3 EMP Blackout pulse (unless player stands inside a powered Sanctuary!)
		if (phase >= 2 && empCooldown <= 0 && dist < 20.0 && !SanctuaryManager.isPosInSanctuary(nearest.blockPosition())) {
			InteractionHand fh = FlashlightManager.findHandWithItem(nearest, NocturneItems.FLASHLIGHT_ON);
			if (fh != null) {
				FlashlightManager.triggerFailure(nearest, fh, 55);
				nearest.sendSystemMessage(Component.literal("[The Architect] An EMP shockwave shorts out your flashlight!"), true);
			}
			empCooldown = (phase == 3) ? 200 : 280;
		}

		// Summon Horror Minions periodically
		if (minionCooldown <= 0 && dist < 44.0) {
			if (phase == 1) {
				ShadeManager.spawnShadeNearPlayer(bossLevel, nearest, false);
			} else {
				CrawlerManager.spawnCrawlerNearPlayer(bossLevel, nearest);
			}
			minionCooldown = (phase == 3) ? 260 : 380;
		}

		// TACTICAL HORROR BANISHMENT DAMAGE: Pin the Architect with Red Flare + Flashlight beam!
		if (tickCounter % 10 == 0) {
			boolean flashOn = Tier2GearManager.hasActiveFlashlight(nearest);
			boolean nearMag = Tier2GearManager.isNearMagnesiumFlare(bossLevel, boss, 12.0);
			boolean nearFlare = nearMag || Tier2GearManager.isNearAnyLitFlare(bossLevel, boss, 10.0);
			Vec3 toBoss = boss.getEyePosition().subtract(nearest.getEyePosition()).normalize();
			boolean hitByBeam = flashOn && nearest.hasLineOfSight(boss) && nearest.getLookAngle().normalize().dot(toBoss) > 0.86 && dist < 28.0;

			float radiantBurn = 0.0f;
			if (hitByBeam && nearMag) {
				radiantBurn = 32.0f;
			} else if (hitByBeam && nearFlare) {
				radiantBurn = 18.0f;
			} else if (nearMag) {
				radiantBurn = 12.0f;
			} else if (hitByBeam || nearFlare) {
				radiantBurn = 6.0f;
			}

			if (radiantBurn > 0.0f) {
				float nextHp = Math.max(0.0f, boss.getHealth() - radiantBurn);
				boss.setHealth(nextHp);
				bossLevel.sendParticles(ParticleTypes.FLAME, boss.getX(), boss.getY() + 1.8, boss.getZ(), 10, 0.7, 1.1, 0.7, 0.04);
				if (nextHp <= 0.01f) {
					Vec3 deathPos = boss.position();
					boss.discard();
					onBossDefeated(server, bossLevel, deathPos);
					return;
				}
			}
		}

		// Pursuit AI
		if (!nearest.isCreative() && !nearest.isSpectator() && tickCounter % 10 == 0) {
			double speed = (phase == 3) ? 1.15 : (phase == 2 ? 1.00 : 0.86);
			boss.setTarget(nearest);
			boss.getNavigation().moveTo(nearest.getX(), nearest.getY(), nearest.getZ(), speed);
		}
	}

	private static void onBossDefeated(MinecraftServer server, ServerLevel level, Vec3 pos) {
		activeBossId = null;
		NocturneSharedState.setFinalBossActive(false);
		CampaignManager.markCurseBroken();
		OtherworldEventManager.stopCurrentEvent(server);

		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.x, pos.y + 1.5, pos.z, 60, 1.4, 2.0, 1.4, 0.08);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1.5, pos.z, 45, 1.2, 1.8, 1.2, 0.06);
		level.playSound(null, pos.x, pos.y + 2.0, pos.z, NocturneSounds.TOWER_POWERUP, SoundSource.AMBIENT, 1.35f, 1.15f);

		// Drop the Legendary Dawn Amulet + rich survival rewards!
		level.addFreshEntity(new ItemEntity(level, pos.x, pos.y + 1.0, pos.z, new ItemStack(NocturneItems.DAWN_AMULET, 1)));
		level.addFreshEntity(new ItemEntity(level, pos.x, pos.y + 1.0, pos.z, new ItemStack(NocturneItems.CALMING_ELIXIR, 3)));
		level.addFreshEntity(new ItemEntity(level, pos.x, pos.y + 1.0, pos.z, new ItemStack(NocturneItems.BATTERY, 4)));

		// Break the storm & usher in Dawn!
		try {
			var src = server.createCommandSourceStack().withSuppressedOutput();
			server.getCommands().performPrefixedCommand(src, "weather clear");
			server.getCommands().performPrefixedCommand(src, "time set 1000");
		} catch (Throwable ignored) {
		}

		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			p.sendSystemMessage(Component.literal("============================================================"), false);
			p.sendSystemMessage(Component.literal("  [VALLEY CURSE BROKEN] THE ARCHITECT OF THE FOG IS BANISHED!"), false);
			p.sendSystemMessage(Component.literal("  First light pierces the ash. Claim the DAWN AMULET from the ruins!"), false);
			p.sendSystemMessage(Component.literal("============================================================"), false);
		}
	}
}
