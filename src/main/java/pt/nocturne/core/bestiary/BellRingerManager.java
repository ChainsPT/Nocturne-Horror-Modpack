package pt.nocturne.core.bestiary;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.event.NocturneSharedState;
import pt.nocturne.core.flashlight.FlashlightManager;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.survival.SanctuaryManager;
import pt.nocturne.core.survival.Tier2GearManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BellRingerManager {
	public static final String BOSS_NAME = "The Bell-Ringer";

	private static final class BossTracker {
		final UUID bossId;
		int ageTicks = 0;
		int tollCooldown = 20;
		int banishExposure = 0;
		int empCooldown = 180;

		BossTracker(UUID bossId) {
			this.bossId = bossId;
		}
	}

	private static final Map<UUID, BossTracker> activeByPlayer = new HashMap<>();
	private static final Map<UUID, Integer> cooldownByPlayer = new HashMap<>();
	private static int tickCounter = 0;

	private BellRingerManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(BellRingerManager::onServerTick);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) continue;
			UUID pid = player.getUUID();
			int cd = cooldownByPlayer.getOrDefault(pid, 4800);
			if (cd > 0) cooldownByPlayer.put(pid, cd - 1);

			BossTracker tr = activeByPlayer.get(pid);
			if (tr != null) {
				Entity e = level.getEntity(tr.bossId);
				if (!(e instanceof Mob boss) || !boss.isAlive()) {
					// If killed in combat, reward player!
					if (e != null) {
						dropBossRewards(level, e.position(), player);
					}
					activeByPlayer.remove(pid);
					cooldownByPlayer.put(pid, 6000 + level.getRandom().nextInt(3600));
					continue;
				}
				tickBoss(level, player, boss, tr);
			} else if (cd <= 0 && tickCounter % 120 == 0) {
				// Natural spawn only during storms or Otherworld Siren events!
				if (!player.isCreative() && !player.isSpectator()
					&& !SanctuaryManager.isPosInSanctuary(player.blockPosition())
					&& (NocturneSharedState.isOtherworldActive() || level.isThundering())
					&& level.getRandom().nextFloat() < 0.16f) {
					spawnBossNearPlayer(level, player, true);
				}
			}
		}
	}

	public static Mob spawnBossNearPlayer(ServerLevel level, ServerPlayer player, boolean ahead) {
		clearPlayerBoss(level, player);
		BlockPos spot = MimicManager.findSpawnSpot(level, player, ahead, 20.0, 30.0);
		if (spot == null) return null;

		Mob boss = MimicManager.createById(level, "iron_golem", "ravager", "wither_skeleton");
		if (boss == null) return null;

		boss.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
		boss.setSilent(true);
		boss.setPersistenceRequired();
		boss.setCustomName(Component.literal(BOSS_NAME));
		boss.setCustomNameVisible(true);
		level.addFreshEntity(boss);

		level.sendParticles(ParticleTypes.LARGE_SMOKE, boss.getX(), boss.getY() + 1.6, boss.getZ(), 32, 0.7, 1.3, 0.7, 0.04);
		level.playSound(null, boss.getX(), boss.getY() + 2.0, boss.getZ(), NocturneSounds.BELL_TOLL, SoundSource.HOSTILE, 1.35f, 0.88f);
		player.sendSystemMessage(Component.literal("[Nocturne] A distant iron bell tolls through the fog... THE BELL-RINGER approaches."), false);

		activeByPlayer.put(player.getUUID(), new BossTracker(boss.getUUID()));
		return boss;
	}

	public static void clearPlayerBoss(ServerLevel level, ServerPlayer player) {
		BossTracker tr = activeByPlayer.remove(player.getUUID());
		if (tr != null) {
			Entity e = level.getEntity(tr.bossId);
			if (e != null) e.discard();
		}
	}

	public static void forceToll(ServerLevel level, ServerPlayer player) {
		level.playSound(null, player.getX(), player.getY() + 2.0, player.getZ(), NocturneSounds.BELL_TOLL, SoundSource.HOSTILE, 1.25f, 0.85f);
	}

	public static String getStatus(ServerLevel level, ServerPlayer player) {
		BossTracker tr = activeByPlayer.get(player.getUUID());
		if (tr == null) return "[Bell-Ringer] No active Bell-Ringer nearby.";
		Entity e = level.getEntity(tr.bossId);
		if (e == null) return "[Bell-Ringer] Inactive.";
		int d = (int) Math.round(Math.sqrt(e.distanceToSqr(player)));
		return "[Bell-Ringer] Marching | Distance: " + d + "m | Banish Progress: " + tr.banishExposure + "/90";
	}

	private static void tickBoss(ServerLevel level, ServerPlayer player, Mob boss, BossTracker tr) {
		tr.ageTicks++;
		tr.tollCooldown--;
		tr.empCooldown--;

		double dist = Math.sqrt(boss.distanceToSqr(player));
		if (dist > 64.0 || tr.ageTicks > 4000) {
			boss.discard();
			activeByPlayer.remove(player.getUUID());
			return;
		}

		// Ominous ash & ember trail
		if (tickCounter % 4 == 0) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, boss.getX(), boss.getY() + 1.4, boss.getZ(), 2, 0.45, 0.9, 0.45, 0.015);
			if (tickCounter % 12 == 0) {
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, boss.getX(), boss.getY() + 2.2, boss.getZ(), 2, 0.3, 0.3, 0.3, 0.01);
			}
		}

		// Periodic deep funeral bell toll that shakes the fog
		if (tr.tollCooldown <= 0) {
			level.playSound(null, boss.getX(), boss.getY() + 2.0, boss.getZ(), NocturneSounds.BELL_TOLL, SoundSource.HOSTILE, 1.20f, 0.84f + level.getRandom().nextFloat() * 0.10f);
			tr.tollCooldown = 140 + level.getRandom().nextInt(60);

			// If close and player has active flashlight, the bell resonance can trigger a brief EMP flicker!
			if (dist < 16.0 && tr.empCooldown <= 0) {
				InteractionHand fh = FlashlightManager.findHandWithItem(player, NocturneItems.FLASHLIGHT_ON);
				if (fh != null) {
					FlashlightManager.triggerFailure(player, fh, 55);
					tr.empCooldown = 260;
				}
			}
		}

		// Can be banished by combining sustained Tactical Flashlight beam + burning Red Flare!
		boolean flashOn = Tier2GearManager.hasActiveFlashlight(player);
		boolean nearMag = Tier2GearManager.isNearMagnesiumFlare(level, boss, 10.5);
		boolean nearFlare = nearMag || Tier2GearManager.isNearAnyLitFlare(level, boss, 8.5);
		Vec3 toBoss = boss.getEyePosition().subtract(player.getEyePosition()).normalize();
		boolean hitByBeam = flashOn && player.hasLineOfSight(boss) && player.getLookAngle().normalize().dot(toBoss) > 0.88 && dist < 24.0;

		if (hitByBeam && nearFlare) {
			tr.banishExposure += nearMag ? 6 : 3;
			level.sendParticles(ParticleTypes.FLAME, boss.getX(), boss.getY() + 1.5, boss.getZ(), 5, 0.5, 0.9, 0.5, 0.03);
			if (tr.banishExposure >= 90) {
				Vec3 pos = boss.position();
				level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1.8, pos.z, 45, 0.8, 1.5, 0.8, 0.06);
				level.playSound(null, pos.x, pos.y + 1.8, pos.z, NocturneSounds.WATCHER_VANISH, SoundSource.HOSTILE, 1.15f, 0.65f);
				dropBossRewards(level, pos, player);
				boss.discard();
				activeByPlayer.remove(player.getUUID());
				return;
			}
		} else if (nearFlare) {
			tr.banishExposure += 1;
		}

		// Slow, unstoppable, terrifying Pyramid-Head march toward the player
		if (!player.isCreative() && !player.isSpectator() && !SanctuaryManager.isPosInSanctuary(player.blockPosition())) {
			if (tickCounter % 10 == 0) {
				boss.setTarget(player);
				boss.getNavigation().moveTo(player.getX(), player.getY(), player.getZ(), 0.78);
			}
		}
	}

	private static void dropBossRewards(ServerLevel level, Vec3 pos, ServerPlayer player) {
		level.addFreshEntity(new ItemEntity(level, pos.x, pos.y + 0.8, pos.z, new ItemStack(NocturneItems.GENERATOR_FUEL, 2)));
		level.addFreshEntity(new ItemEntity(level, pos.x, pos.y + 0.8, pos.z, new ItemStack(NocturneItems.CALMING_ELIXIR, 2)));
		level.addFreshEntity(new ItemEntity(level, pos.x, pos.y + 0.8, pos.z, new ItemStack(NocturneItems.BATTERY, 3)));
		player.sendSystemMessage(Component.literal("[Nocturne] The Bell-Ringer dissolves into rusted ash, leaving behind rare survival relics!"), false);
	}
}
