package pt.nocturne.core.watcher;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.flashlight.FlashlightManager;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class WatcherManager {
	public static final String WATCHER_TAG = "nocturne_watcher";
	private static final String WATCHER_NAME = "The Watcher";
	private static final String[] WATCHER_ENTITY_IDS = {
		"wither_skeleton",
		"stray",
		"skeleton",
		"husk",
		"zombie"
	};

	public enum WatcherState {
		STALKING,
		FROZEN,
		RETREATING,
		AMBUSH
	}

	private static final class WatcherTracker {
		final UUID watcherId;
		final UUID targetPlayerId;
		WatcherState state = WatcherState.STALKING;
		int ageTicks = 0;
		int beamExposureTicks = 0;
		int stareTicks = 0;
		int ambushTicks = 0;
		int stealthLossTicks = 0;
		boolean playedStareCue = false;
		boolean triggeredBlackout = false;

		WatcherTracker(UUID watcherId, UUID targetPlayerId) {
			this.watcherId = watcherId;
			this.targetPlayerId = targetPlayerId;
		}
	}

	private static final Map<UUID, WatcherTracker> activeByPlayer = new HashMap<>();
	private static final Map<UUID, Integer> spawnCooldownByPlayer = new HashMap<>();
	private static int tickCounter = 0;

	private WatcherManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WatcherManager::onServerTick);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) {
				continue;
			}

			UUID playerId = player.getUUID();
			int cd = spawnCooldownByPlayer.getOrDefault(playerId, 600);
			if (cd > 0) {
				spawnCooldownByPlayer.put(playerId, cd - 1);
			}

			WatcherTracker tracker = activeByPlayer.get(playerId);
			if (tracker != null) {
				Entity entity = level.getEntity(tracker.watcherId);
				if (!(entity instanceof Mob watcher) || !watcher.isAlive()) {
					activeByPlayer.remove(playerId);
					spawnCooldownByPlayer.put(playerId, 1600 + level.getRandom().nextInt(1200));
					continue;
				}
				tickWatcherAI(level, player, watcher, tracker);
			} else if (cd <= 0 && tickCounter % 40 == 0) {
				tryNaturalFogSpawn(level, player);
			}
		}
	}

	private static void tryNaturalFogSpawn(ServerLevel level, ServerPlayer player) {
		BlockPos playerPos = player.blockPosition();
		int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, playerPos.getX(), playerPos.getZ());
		BlockPos skySamplePos = new BlockPos(playerPos.getX(), surfaceY + 4, playerPos.getZ());

		boolean isNight = level.getMaxLocalRawBrightness(skySamplePos) <= 7;
		boolean isStorm = level.isRaining();
		boolean inDarkness = level.getMaxLocalRawBrightness(playerPos) <= 4;

		if (!isNight && !isStorm && !inDarkness) {
			return;
		}

		float chance = 0.03f;
		if (isNight) chance += 0.04f;
		if (isStorm) chance += 0.04f;
		if (inDarkness) chance += 0.03f;

		if (level.getRandom().nextFloat() < chance) {
			Mob spawned = spawnWatcherNearPlayer(level, player, false);
			if (spawned != null) {
				level.playSound(
					null, spawned.getX(), spawned.getY() + 1.5, spawned.getZ(),
					NocturneSounds.OTHERWORLD_DRONE, SoundSource.HOSTILE,
					0.24f, 0.88f
				);
			}
		}
	}

	private static Mob createWatcherMob(ServerLevel level) {
		for (String entityName : WATCHER_ENTITY_IDS) {
			Identifier id = Identifier.fromNamespaceAndPath("minecraft", entityName);
			Optional<EntityType<?>> optType = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
			if (optType.isPresent()) {
				Entity created = optType.get().create(level, EntitySpawnReason.EVENT);
				if (created instanceof Mob mob) {
					return mob;
				}
			}
		}
		return null;
	}

	public static Mob spawnWatcherNearPlayer(ServerLevel level, ServerPlayer player, boolean inFrontOfPlayer) {
		clearPlayerWatcher(level, player);

		Vec3 look = player.getLookAngle();
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (forward.lengthSqr() < 0.001) {
			forward = new Vec3(0.0, 0.0, 1.0);
		}
		forward = forward.normalize();
		double baseAngle = Math.atan2(forward.z, forward.x);

		var rand = level.getRandom();
		BlockPos validPos = null;

		for (int attempt = 0; attempt < 16; attempt++) {
			double angleOffset;
			if (inFrontOfPlayer) {
				angleOffset = (rand.nextDouble() - 0.5) * 0.55;
			} else {
				double side = rand.nextBoolean() ? 1.0 : -1.0;
				angleOffset = side * (1.1 + rand.nextDouble() * 1.9);
			}

			double dist = inFrontOfPlayer ? (17.0 + rand.nextDouble() * 5.0) : (19.0 + rand.nextDouble() * 7.0);
			int tx = (int) Math.floor(player.getX() + Math.cos(baseAngle + angleOffset) * dist);
			int tz = (int) Math.floor(player.getZ() + Math.sin(baseAngle + angleOffset) * dist);

			BlockPos candidate = findSafeStandPos(level, tx, tz, (int) Math.floor(player.getY()));
			if (candidate != null) {
				validPos = candidate;
				break;
			}
		}

		if (validPos == null) {
			return null;
		}

		Mob watcher = createWatcherMob(level);
		if (watcher == null) {
			return null;
		}

		watcher.setPos(validPos.getX() + 0.5, validPos.getY(), validPos.getZ() + 0.5);
		facePlayer(watcher, player);
		watcher.setSilent(true);
		watcher.setPersistenceRequired();
		watcher.setCustomName(Component.literal(WATCHER_NAME));
		watcher.setCustomNameVisible(false);
		watcher.addTag(WATCHER_TAG);
		watcher.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		watcher.setTarget(null);

		level.addFreshEntity(watcher);

		level.sendParticles(
			ParticleTypes.LARGE_SMOKE,
			watcher.getX(), watcher.getY() + 1.2, watcher.getZ(),
			14, 0.35, 0.9, 0.35, 0.02
		);

		WatcherTracker tracker = new WatcherTracker(watcher.getUUID(), player.getUUID());
		activeByPlayer.put(player.getUUID(), tracker);
		return watcher;
	}

	private static BlockPos findSafeStandPos(ServerLevel level, int x, int z, int refY) {
		int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		if (Math.abs(surfaceY - refY) <= 10) {
			BlockPos pos = new BlockPos(x, surfaceY, z);
			if (isStandable(level, pos)) {
				return pos;
			}
		}

		for (int dy = -4; dy <= 6; dy++) {
			BlockPos pos = new BlockPos(x, refY + dy, z);
			if (isStandable(level, pos)) {
				return pos;
			}
		}
		return null;
	}

	private static boolean isStandable(ServerLevel level, BlockPos pos) {
		BlockPos below = pos.below();
		return !level.getBlockState(below).isAir()
			&& level.getFluidState(below).isEmpty()
			&& level.getBlockState(pos).isAir()
			&& level.getBlockState(pos.above()).isAir()
			&& level.getBlockState(pos.above(2)).isAir();
	}

	private static void tickWatcherAI(ServerLevel level, ServerPlayer player, Mob watcher, WatcherTracker tracker) {
		tracker.ageTicks++;

		if (!watcher.getMainHandItem().isEmpty()) {
			watcher.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		}

		if (tickCounter % 5 == 0) {
			level.sendParticles(
				ParticleTypes.SMOKE,
				watcher.getX(), watcher.getY() + 1.15, watcher.getZ(),
				2, 0.28, 0.75, 0.28, 0.008
			);
		}

		double dist = Math.sqrt(watcher.distanceToSqr(player));

		if (dist > 44.0 || tracker.ageTicks > 2400) {
			vanishWatcher(level, player, watcher, false);
			return;
		}

		InteractionHand flashOnHand = FlashlightManager.findHandWithItem(player, NocturneItems.FLASHLIGHT_ON);
		boolean flashlightOn = (flashOnHand != null);
		boolean flashlightDead = FlashlightManager.findHandWithItem(player, NocturneItems.FLASHLIGHT_DEAD) != null;
		boolean holdingLitFlare = FlashlightManager.findHandWithItem(player, NocturneItems.FLARE_LIT) != null;

		boolean nearGroundFlare = !level.getEntitiesOfClass(
			ItemEntity.class,
			watcher.getBoundingBox().inflate(7.5),
			e -> e.isAlive() && e.getItem().is(NocturneItems.FLARE_LIT)
		).isEmpty();

		Vec3 eyePos = player.getEyePosition();
		Vec3 lookDir = player.getLookAngle().normalize();
		Vec3 toWatcher = watcher.getEyePosition().subtract(eyePos).normalize();
		double viewDot = lookDir.dot(toWatcher);

		boolean hasLos = player.hasLineOfSight(watcher);
		boolean playerLooking = hasLos && viewDot > 0.80 && dist < 34.0;
		boolean hitByFlashlight = hasLos && flashlightOn && viewDot > 0.90 && dist < 32.0;
		boolean hitByFlare = (holdingLitFlare && dist < 11.0 && hasLos) || nearGroundFlare;

		boolean playerHidingInDark = player.isShiftKeyDown()
			&& !flashlightOn
			&& !holdingLitFlare
			&& level.getMaxLocalRawBrightness(player.blockPosition()) <= 5;

		if (hitByFlare) {
			tracker.beamExposureTicks += 3;
			if (tracker.beamExposureTicks >= 22) {
				vanishWatcher(level, player, watcher, true);
				return;
			}
		}

		switch (tracker.state) {
			case STALKING -> {
				watcher.setTarget(null);
				facePlayer(watcher, player);

				if (playerLooking) {
					tracker.state = WatcherState.FROZEN;
					watcher.getNavigation().stop();
					if (!tracker.playedStareCue) {
						tracker.playedStareCue = true;
						level.playSound(
							null, watcher.getX(), watcher.getY() + 1.8, watcher.getZ(),
							NocturneSounds.WATCHER_STARE, SoundSource.HOSTILE,
							0.46f, 0.95f
						);
					}
					break;
				}

				if (playerHidingInDark && dist > 6.5) {
					watcher.getNavigation().stop();
					tracker.stealthLossTicks++;
					if (tracker.stealthLossTicks >= 120) {
						vanishWatcher(level, player, watcher, false);
					}
					break;
				} else {
					tracker.stealthLossTicks = Math.max(0, tracker.stealthLossTicks - 1);
				}

				if (dist > 11.0) {
					if (tickCounter % 10 == 0) {
						watcher.getNavigation().moveTo(player.getX(), player.getY(), player.getZ(), 0.92);
					}
				} else {
					enterAmbush(level, player, watcher, tracker, flashOnHand);
				}
			}

			case FROZEN -> {
				watcher.setTarget(null);
				watcher.getNavigation().stop();
				facePlayer(watcher, player);

				if (!playerLooking) {
					tracker.stareTicks = Math.max(0, tracker.stareTicks - 2);
					tracker.beamExposureTicks = Math.max(0, tracker.beamExposureTicks - 1);
					tracker.state = WatcherState.STALKING;
					break;
				}

				tracker.stareTicks++;

				if (flashlightDead && dist < 24.0) {
					enterAmbush(level, player, watcher, tracker, null);
					break;
				}

				if (hitByFlashlight) {
					tracker.beamExposureTicks++;
					if (tracker.beamExposureTicks == 15) {
						level.playSound(
							null, watcher.getX(), watcher.getY() + 1.6, watcher.getZ(),
							SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.HOSTILE,
							0.38f, 0.70f
						);
					}
					if (tracker.beamExposureTicks >= 42) {
						if (!tracker.triggeredBlackout && dist < 22.0 && level.getRandom().nextFloat() < 0.35f) {
							enterAmbush(level, player, watcher, tracker, flashOnHand);
						} else {
							tracker.state = WatcherState.RETREATING;
							tracker.beamExposureTicks = 0;
						}
					}
				} else if (tracker.stareTicks >= 100 && dist < 20.0) {
					enterAmbush(level, player, watcher, tracker, flashOnHand);
				}
			}

			case RETREATING -> {
				watcher.setTarget(null);
				Vec3 away = watcher.position().subtract(player.position());
				away = new Vec3(away.x, 0.0, away.z);
				if (away.lengthSqr() < 0.01) {
					away = new Vec3(1.0, 0.0, 0.0);
				}
				away = away.normalize();

				if (tickCounter % 8 == 0) {
					double rx = watcher.getX() + away.x * 10.0;
					double rz = watcher.getZ() + away.z * 10.0;
					watcher.getNavigation().moveTo(rx, watcher.getY(), rz, 1.25);
				}

				if (hitByFlashlight) {
					tracker.beamExposureTicks++;
				}

				if (dist >= 27.0 || tracker.beamExposureTicks >= 35) {
					vanishWatcher(level, player, watcher, true);
				}
			}

			case AMBUSH -> {
				tracker.ambushTicks++;

				if (!player.isCreative() && !player.isSpectator()) {
					watcher.setTarget(player);
				}
				if (tickCounter % 6 == 0) {
					watcher.getNavigation().moveTo(player.getX(), player.getY(), player.getZ(), 1.32);
				}

				if (hitByFlashlight && !flashlightDead) {
					tracker.beamExposureTicks += 2;
					if (tracker.beamExposureTicks >= 36) {
						vanishWatcher(level, player, watcher, true);
						return;
					}
				}

				if (tracker.ambushTicks >= 180) {
					vanishWatcher(level, player, watcher, true);
				}
			}
		}
	}

	public static boolean forceAmbush(ServerLevel level, ServerPlayer player) {
		WatcherTracker tracker = activeByPlayer.get(player.getUUID());
		if (tracker == null) {
			return false;
		}
		Entity entity = level.getEntity(tracker.watcherId);
		if (!(entity instanceof Mob watcher) || !watcher.isAlive()) {
			return false;
		}
		InteractionHand flashOnHand = FlashlightManager.findHandWithItem(player, NocturneItems.FLASHLIGHT_ON);
		enterAmbush(level, player, watcher, tracker, flashOnHand);
		return true;
	}

	private static void enterAmbush(
		ServerLevel level,
		ServerPlayer player,
		Mob watcher,
		WatcherTracker tracker,
		InteractionHand flashOnHand
	) {
		tracker.state = WatcherState.AMBUSH;
		tracker.ambushTicks = 0;
		tracker.beamExposureTicks = 0;

		if (flashOnHand != null && !tracker.triggeredBlackout) {
			tracker.triggeredBlackout = true;
			FlashlightManager.triggerFailure(player, flashOnHand, 65);
		}

		level.playSound(
			null, watcher.getX(), watcher.getY() + 1.6, watcher.getZ(),
			NocturneSounds.WATCHER_STARE, SoundSource.HOSTILE,
			0.50f, 0.80f
		);
	}

	private static void vanishWatcher(ServerLevel level, ServerPlayer player, Mob watcher, boolean dramatic) {
		if (dramatic) {
			level.playSound(
				null, watcher.getX(), watcher.getY() + 1.4, watcher.getZ(),
				NocturneSounds.WATCHER_VANISH, SoundSource.HOSTILE,
				0.42f, 0.92f
			);
			level.sendParticles(
				ParticleTypes.LARGE_SMOKE,
				watcher.getX(), watcher.getY() + 1.2, watcher.getZ(),
				24, 0.45, 0.95, 0.45, 0.03
			);
		}
		watcher.discard();
		activeByPlayer.remove(player.getUUID());
		spawnCooldownByPlayer.put(player.getUUID(), 1800 + level.getRandom().nextInt(1400));
	}

	public static int clearPlayerWatcher(ServerLevel level, ServerPlayer player) {
		int removed = 0;
		WatcherTracker tracker = activeByPlayer.remove(player.getUUID());
		if (tracker != null) {
			Entity e = level.getEntity(tracker.watcherId);
			if (e != null) {
				e.discard();
				removed++;
			}
		}
		List<Mob> orphans = level.getEntitiesOfClass(
			Mob.class,
			player.getBoundingBox().inflate(64.0),
			m -> m.hasCustomName() && WATCHER_NAME.equals(m.getCustomName().getString())
		);
		for (Mob orphan : orphans) {
			orphan.discard();
			removed++;
		}
		spawnCooldownByPlayer.put(player.getUUID(), 1200);
		return removed;
	}

	public static String getStatusText(ServerLevel level, ServerPlayer player) {
		WatcherTracker tracker = activeByPlayer.get(player.getUUID());
		if (tracker == null) {
			int cdSec = spawnCooldownByPlayer.getOrDefault(player.getUUID(), 0) / 20;
			return "[Watcher] None active. Next stalk check in ~" + cdSec + "s.";
		}
		Entity e = level.getEntity(tracker.watcherId);
		if (!(e instanceof Mob watcher) || !watcher.isAlive()) {
			return "[Watcher] Lost in the fog.";
		}
		int dist = (int) Math.round(Math.sqrt(watcher.distanceToSqr(player)));
		return "[Watcher] State: " + tracker.state.name() + " | Distance: " + dist + " blocks.";
	}

	private static void facePlayer(Mob watcher, ServerPlayer player) {
		watcher.getLookControl().setLookAt(player.getX(), player.getEyeY(), player.getZ());
		double dx = player.getX() - watcher.getX();
		double dz = player.getZ() - watcher.getZ();
		float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		watcher.setYRot(yaw);
		watcher.setYHeadRot(yaw);
	}
}
