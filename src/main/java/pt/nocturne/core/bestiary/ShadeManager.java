package pt.nocturne.core.bestiary;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.flashlight.FlashlightManager;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.survival.SanctuaryManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ShadeManager {
	public static final String SHADE_NAME = "The Shade";

	private static final class ShadeTracker {
		final UUID entityId;
		int ageTicks = 0;
		int lightExposure = 0;
		int snuffCooldown = 30;

		ShadeTracker(UUID entityId) {
			this.entityId = entityId;
		}
	}

	private static final Map<UUID, ShadeTracker> activeByPlayer = new HashMap<>();
	private static final Map<UUID, Integer> cooldownByPlayer = new HashMap<>();
	private static int tickCounter = 0;

	private ShadeManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ShadeManager::onServerTick);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) continue;
			UUID pid = player.getUUID();
			int cd = cooldownByPlayer.getOrDefault(pid, 1900);
			if (cd > 0) cooldownByPlayer.put(pid, cd - 1);

			ShadeTracker tr = activeByPlayer.get(pid);
			if (tr != null) {
				Entity e = level.getEntity(tr.entityId);
				if (!(e instanceof Mob shade) || !shade.isAlive()) {
					activeByPlayer.remove(pid);
					cooldownByPlayer.put(pid, 2400 + level.getRandom().nextInt(1800));
					continue;
				}
				tickShade(level, player, shade, tr);
			} else if (cd <= 0 && tickCounter % 80 == 0) {
				if (!player.isCreative() && !player.isSpectator()
					&& !SanctuaryManager.isPosInSanctuary(player.blockPosition())
					&& level.getMaxLocalRawBrightness(player.blockPosition()) <= 5
					&& level.getRandom().nextFloat() < 0.22f) {
					spawnShadeNearPlayer(level, player, false);
				}
			}
		}
	}

	public static Mob spawnShadeNearPlayer(ServerLevel level, ServerPlayer player, boolean ahead) {
		clearPlayerShade(level, player);
		BlockPos spot = MimicManager.findSpawnSpot(level, player, ahead, 12.0, 20.0);
		if (spot == null) return null;

		Mob shade = MimicManager.createById(level, "stray", "skeleton", "wither_skeleton");
		if (shade == null) return null;

		shade.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
		shade.setSilent(true);
		shade.setPersistenceRequired();
		shade.setCustomName(Component.literal(SHADE_NAME));
		shade.setCustomNameVisible(false);
		shade.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		level.addFreshEntity(shade);

		level.sendParticles(ParticleTypes.SOUL, shade.getX(), shade.getY() + 1.0, shade.getZ(), 14, 0.4, 0.8, 0.4, 0.02);
		level.playSound(null, shade.getX(), shade.getY() + 1.3, shade.getZ(), NocturneSounds.HALLUCINATION_WHISPER, SoundSource.HOSTILE, 0.65f, 0.68f);

		activeByPlayer.put(player.getUUID(), new ShadeTracker(shade.getUUID()));
		return shade;
	}

	public static void clearPlayerShade(ServerLevel level, ServerPlayer player) {
		ShadeTracker tr = activeByPlayer.remove(player.getUUID());
		if (tr != null) {
			Entity e = level.getEntity(tr.entityId);
			if (e != null) e.discard();
		}
	}

	public static String getStatus(ServerLevel level, ServerPlayer player) {
		ShadeTracker tr = activeByPlayer.get(player.getUUID());
		if (tr == null) return "[Shade] No active Shade nearby.";
		Entity e = level.getEntity(tr.entityId);
		if (e == null) return "[Shade] Inactive.";
		int d = (int) Math.round(Math.sqrt(e.distanceToSqr(player)));
		return "[Shade] Active | Distance: " + d + "m | Light Burn: " + tr.lightExposure + "/50";
	}

	private static void tickShade(ServerLevel level, ServerPlayer player, Mob shade, ShadeTracker tr) {
		tr.ageTicks++;
		tr.snuffCooldown--;

		if (!shade.getMainHandItem().isEmpty()) {
			shade.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		}

		double dist = Math.sqrt(shade.distanceToSqr(player));
		if (dist > 44.0 || tr.ageTicks > 2400) {
			shade.discard();
			activeByPlayer.remove(player.getUUID());
			return;
		}

		if (tickCounter % 4 == 0) {
			level.sendParticles(ParticleTypes.SMOKE, shade.getX(), shade.getY() + 1.0, shade.getZ(), 2, 0.25, 0.7, 0.25, 0.01);
			if (tickCounter % 12 == 0) {
				level.sendParticles(ParticleTypes.SOUL, shade.getX(), shade.getY() + 1.3, shade.getZ(), 1, 0.2, 0.3, 0.2, 0.01);
			}
		}

		// Snuffs out torches within 5 blocks to plunge corridors into darkness!
		if (tr.snuffCooldown <= 0) {
			tr.snuffCooldown = 35;
			BlockPos base = shade.blockPosition();
			for (int dx = -4; dx <= 4; dx++) {
				for (int dy = -2; dy <= 3; dy++) {
					for (int dz = -4; dz <= 4; dz++) {
						BlockPos p = base.offset(dx, dy, dz);
						BlockState st = level.getBlockState(p);
						if (st.is(Blocks.TORCH) || st.is(Blocks.WALL_TORCH)) {
							level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
							level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 0.4, p.getZ() + 0.5, 6, 0.15, 0.2, 0.15, 0.01);
							level.playSound(null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.45f, 0.85f);
							break;
						}
					}
				}
			}
		}

		// Check direct light exposure (Flashlight beam or Red Flare freezes and burns The Shade!)
		InteractionHand flashHand = FlashlightManager.findHandWithItem(player, NocturneItems.FLASHLIGHT_ON);
		boolean holdingFlare = FlashlightManager.findHandWithItem(player, NocturneItems.FLARE_LIT) != null;
		boolean nearFlare = !level.getEntitiesOfClass(
			ItemEntity.class, shade.getBoundingBox().inflate(7.5),
			i -> i.isAlive() && i.getItem().is(NocturneItems.FLARE_LIT)
		).isEmpty();

		Vec3 toShade = shade.getEyePosition().subtract(player.getEyePosition()).normalize();
		boolean inBeam = flashHand != null && player.hasLineOfSight(shade) && player.getLookAngle().normalize().dot(toShade) > 0.90 && dist < 24.0;

		if (inBeam || nearFlare || (holdingFlare && dist < 8.0)) {
			shade.getNavigation().stop();
			shade.setDeltaMovement(Vec3.ZERO);
			tr.lightExposure += nearFlare ? 3 : 2;
			if (tr.lightExposure >= 50) {
				level.sendParticles(ParticleTypes.SOUL, shade.getX(), shade.getY() + 1.0, shade.getZ(), 24, 0.45, 0.85, 0.45, 0.04);
				level.playSound(null, shade.getX(), shade.getY() + 1.0, shade.getZ(), NocturneSounds.WATCHER_VANISH, SoundSource.HOSTILE, 0.72f, 1.15f);
				shade.discard();
				activeByPlayer.remove(player.getUUID());
			}
			return;
		}

		// In shadow: surges swiftly toward the player!
		if (!player.isCreative() && !player.isSpectator() && tickCounter % 6 == 0) {
			shade.setTarget(player);
			shade.getNavigation().moveTo(player.getX(), player.getY(), player.getZ(), 1.42);
		}
	}
}
