package pt.nocturne.core.hollow;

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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.flashlight.FlashlightManager;
import pt.nocturne.core.radio.PocketRadioManager;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class HollowManager {
	private static final String HOLLOW_NAME = "The Hollow";
	private static final String[] HOLLOW_ENTITY_IDS = {
		"husk",
		"drowned",
		"zombie",
		"skeleton"
	};

	public enum HollowState {
		PROWLING,
		INVESTIGATING,
		RECOILING,
		FRENZY
	}

	private static final class HollowTracker {
		final UUID hollowId;
		final UUID targetPlayerId;
		HollowState state = HollowState.PROWLING;
		int ageTicks = 0;
		int lightBurnTicks = 0;
		int frenzyTicks = 0;
		int investigateTicks = 0;
		int breathCooldown = 60;
		int shriekCooldown = 0;
		Vec3 lastHeardPos = null;
		Vec3 prowlTarget = null;

		HollowTracker(UUID hollowId, UUID targetPlayerId) {
			this.hollowId = hollowId;
			this.targetPlayerId = targetPlayerId;
		}
	}

	private static final Map<UUID, HollowTracker> activeByPlayer = new HashMap<>();
	private static final Map<UUID, Integer> spawnCooldownByPlayer = new HashMap<>();
	private static int tickCounter = 0;

	private HollowManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HollowManager::onServerTick);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) {
				continue;
			}

			UUID playerId = player.getUUID();
			int cd = spawnCooldownByPlayer.getOrDefault(playerId, 1100);
			if (cd > 0) {
				spawnCooldownByPlayer.put(playerId, cd - 1);
			}

			HollowTracker tracker = activeByPlayer.get(playerId);
			if (tracker != null) {
				Entity entity = level.getEntity(tracker.hollowId);
				if (!(entity instanceof Mob hollow) || !hollow.isAlive()) {
					activeByPlayer.remove(playerId);
					spawnCooldownByPlayer.put(playerId, 1800 + level.getRandom().nextInt(1400));
					continue;
				}
				tickHollowAI(level, player, hollow, tracker);
			} else if (cd <= 0 && tickCounter % 60 == 0) {
				tryNaturalSpawn(level, player);
			}
		}
	}

	private static void tryNaturalSpawn(ServerLevel level, ServerPlayer player) {
		BlockPos pPos = player.blockPosition();
		int localLight = level.getMaxLocalRawBrightness(pPos);
		boolean inDarkness = localLight <= 5;
		boolean isStorm = level.isRaining();

		if (!inDarkness && !isStorm) {
			return;
		}

		float chance = inDarkness ? 0.045f : 0.02f;
		if (player.isSprinting()) {
			chance += 0.035f;
		}

		if (level.getRandom().nextFloat() < chance) {
			Mob spawned = spawnHollowNearPlayer(level, player, false);
			if (spawned != null) {
				level.playSound(
					null, spawned.getX(), spawned.getY() + 1.4, spawned.getZ(),
					NocturneSounds.HOLLOW_BREATH, SoundSource.HOSTILE,
					0.38f, 0.86f
				);
			}
		}
	}

	private static Mob createHollowMob(ServerLevel level) {
		for (String entityName : HOLLOW_ENTITY_IDS) {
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

	public static Mob spawnHollowNearPlayer(ServerLevel level, ServerPlayer player, boolean inFrontOfPlayer) {
		clearPlayerHollow(level, player);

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
			double angleOffset = inFrontOfPlayer
				? (rand.nextDouble() - 0.5) * 0.55
				: (rand.nextDouble() * Math.PI * 2.0);
			double dist = inFrontOfPlayer ? (13.0 + rand.nextDouble() * 4.0) : (16.0 + rand.nextDouble() * 7.0);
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

		Mob hollow = createHollowMob(level);
		if (hollow == null) {
			return null;
		}

		hollow.setPos(validPos.getX() + 0.5, validPos.getY(), validPos.getZ() + 0.5);
		hollow.setSilent(true);
		hollow.setPersistenceRequired();
		hollow.setCustomName(Component.literal(HOLLOW_NAME));
		hollow.setCustomNameVisible(false);
		hollow.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		hollow.setTarget(null);

		level.addFreshEntity(hollow);

		level.sendParticles(
			ParticleTypes.LARGE_SMOKE,
			hollow.getX(), hollow.getY() + 1.0, hollow.getZ(),
			10, 0.35, 0.7, 0.35, 0.02
		);

		HollowTracker tracker = new HollowTracker(hollow.getUUID(), player.getUUID());
		activeByPlayer.put(player.getUUID(), tracker);
		return hollow;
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
			&& level.getBlockState(pos.above()).isAir();
	}

	private static double getPlayerNoiseRadius(ServerPlayer player) {
		double radius = 0.0;
		Vec3 vel = player.getDeltaMovement();
		double horizSpeedSq = vel.x * vel.x + vel.z * vel.z;

		if (player.isSprinting()) {
			radius = Math.max(radius, 22.0);
		} else if (!player.isShiftKeyDown() && horizSpeedSq > 0.008) {
			radius = Math.max(radius, 13.0);
		}

		if (!player.onGround() && !player.isShiftKeyDown()) {
			radius = Math.max(radius, 17.0);
		}

		if (PocketRadioManager.isRadioLoud(player)) {
			radius = Math.max(radius, 16.0);
		}

		return radius;
	}

	private static void tickHollowAI(ServerLevel level, ServerPlayer player, Mob hollow, HollowTracker tracker) {
		tracker.ageTicks++;
		tracker.breathCooldown--;
		if (tracker.shriekCooldown > 0) {
			tracker.shriekCooldown--;
		}

		if (!hollow.getMainHandItem().isEmpty()) {
			hollow.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		}

		// Spaced, subtle raspy breathing (every 4.5 to 7.5s, or 3s in frenzy)
		if (tracker.breathCooldown <= 0) {
			float pitch = (tracker.state == HollowState.FRENZY) ? 1.12f : (0.84f + level.getRandom().nextFloat() * 0.14f);
			level.playSound(
				null, hollow.getX(), hollow.getY() + 1.4, hollow.getZ(),
				NocturneSounds.HOLLOW_BREATH, SoundSource.HOSTILE,
				0.32f, pitch
			);
			tracker.breathCooldown = (tracker.state == HollowState.FRENZY) ? 60 : (95 + level.getRandom().nextInt(60));
		}

		if (tickCounter % 6 == 0) {
			level.sendParticles(
				ParticleTypes.SMOKE,
				hollow.getX(), hollow.getY() + 0.9, hollow.getZ(),
				1, 0.25, 0.55, 0.25, 0.006
			);
		}

		double dist = Math.sqrt(hollow.distanceToSqr(player));
		if (dist > 44.0 || tracker.ageTicks > 2600) {
			despawnHollow(level, player, hollow, false);
			return;
		}

		InteractionHand flashOnHand = FlashlightManager.findHandWithItem(player, NocturneItems.FLASHLIGHT_ON);
		boolean flashlightOn = (flashOnHand != null);
		boolean flashlightDead = FlashlightManager.findHandWithItem(player, NocturneItems.FLASHLIGHT_DEAD) != null;
		boolean holdingLitFlare = FlashlightManager.findHandWithItem(player, NocturneItems.FLARE_LIT) != null;

		boolean nearGroundFlare = !level.getEntitiesOfClass(
			ItemEntity.class,
			hollow.getBoundingBox().inflate(8.0),
			e -> e.isAlive() && e.getItem().is(NocturneItems.FLARE_LIT)
		).isEmpty();

		Vec3 eyePos = player.getEyePosition();
		Vec3 lookDir = player.getLookAngle().normalize();
		Vec3 toHollow = hollow.getEyePosition().subtract(eyePos).normalize();
		boolean hasLos = player.hasLineOfSight(hollow);

		boolean hitByBeam = hasLos && flashlightOn && lookDir.dot(toHollow) > 0.89 && dist < 26.0;
		boolean hitByFlare = (holdingLitFlare && dist < 10.5 && hasLos) || nearGroundFlare;

		double noiseRadius = getPlayerNoiseRadius(player);
		boolean heardPlayer = (dist <= noiseRadius) || (dist < 3.4);

		if (flashlightDead && dist < 18.0 && tracker.state != HollowState.FRENZY && !hitByFlare) {
			enterFrenzy(level, hollow, tracker);
		}

		if (hitByBeam || hitByFlare) {
			if (tracker.state != HollowState.RECOILING) {
				tracker.state = HollowState.RECOILING;
				if (tracker.shriekCooldown <= 0) {
					level.playSound(
						null, hollow.getX(), hollow.getY() + 1.5, hollow.getZ(),
						NocturneSounds.HOLLOW_SHRIEK, SoundSource.HOSTILE,
						0.42f, 1.08f
					);
					tracker.shriekCooldown = 80;
				}
			}
			tracker.lightBurnTicks += hitByFlare ? 3 : 1;
			if (tracker.lightBurnTicks >= 55) {
				despawnHollow(level, player, hollow, true);
				return;
			}
		} else {
			tracker.lightBurnTicks = Math.max(0, tracker.lightBurnTicks - 1);
		}

		switch (tracker.state) {
			case PROWLING -> {
				hollow.setTarget(null);
				if (heardPlayer) {
					tracker.lastHeardPos = player.position();
					tracker.investigateTicks = 0;
					tracker.state = HollowState.INVESTIGATING;
					break;
				}

				if (tickCounter % 50 == 0 || tracker.prowlTarget == null) {
					var rand = level.getRandom();
					double angle = rand.nextDouble() * Math.PI * 2.0;
					double r = 5.0 + rand.nextDouble() * 8.0;
					tracker.prowlTarget = new Vec3(
						hollow.getX() + Math.cos(angle) * r,
						hollow.getY(),
						hollow.getZ() + Math.sin(angle) * r
					);
					hollow.getNavigation().moveTo(tracker.prowlTarget.x, tracker.prowlTarget.y, tracker.prowlTarget.z, 0.78);
				}
			}

			case INVESTIGATING -> {
				hollow.setTarget(null);
				tracker.investigateTicks++;

				if (heardPlayer) {
					tracker.lastHeardPos = player.position();
					tracker.investigateTicks = 0;
					if (dist < 7.5 || (dist < 13.0 && level.getMaxLocalRawBrightness(player.blockPosition()) <= 4)) {
						enterFrenzy(level, hollow, tracker);
						break;
					}
				}

				if (tracker.lastHeardPos != null && tickCounter % 8 == 0) {
					hollow.getNavigation().moveTo(
						tracker.lastHeardPos.x, tracker.lastHeardPos.y, tracker.lastHeardPos.z, 1.15
					);
				}

				if (tracker.investigateTicks >= 100) {
					tracker.state = HollowState.PROWLING;
					tracker.lastHeardPos = null;
				}
			}

			case RECOILING -> {
				hollow.setTarget(null);
				if (!hitByBeam && !hitByFlare) {
					tracker.state = HollowState.PROWLING;
					break;
				}

				Vec3 away = hollow.position().subtract(player.position());
				away = new Vec3(away.x, 0.0, away.z);
				if (away.lengthSqr() < 0.01) {
					away = new Vec3(1.0, 0.0, 0.0);
				}
				away = away.normalize();

				if (tickCounter % 8 == 0) {
					hollow.getNavigation().moveTo(
						hollow.getX() + away.x * 7.0, hollow.getY(), hollow.getZ() + away.z * 7.0, 1.25
					);
				}
			}

			case FRENZY -> {
				tracker.frenzyTicks++;
				if (!player.isCreative() && !player.isSpectator()) {
					hollow.setTarget(player);
				}
				if (tickCounter % 6 == 0) {
					hollow.getNavigation().moveTo(player.getX(), player.getY(), player.getZ(), 1.38);
				}

				if (tracker.frenzyTicks >= 200) {
					tracker.state = HollowState.PROWLING;
					tracker.frenzyTicks = 0;
					hollow.setTarget(null);
				}
			}
		}
	}

	public static boolean forceFrenzy(ServerLevel level, ServerPlayer player) {
		HollowTracker tracker = activeByPlayer.get(player.getUUID());
		if (tracker == null) {
			return false;
		}
		Entity entity = level.getEntity(tracker.hollowId);
		if (!(entity instanceof Mob hollow) || !hollow.isAlive()) {
			return false;
		}
		enterFrenzy(level, hollow, tracker);
		return true;
	}

	private static void enterFrenzy(ServerLevel level, Mob hollow, HollowTracker tracker) {
		tracker.state = HollowState.FRENZY;
		tracker.frenzyTicks = 0;
		if (tracker.shriekCooldown <= 0) {
			level.playSound(
				null, hollow.getX(), hollow.getY() + 1.5, hollow.getZ(),
				NocturneSounds.HOLLOW_SHRIEK, SoundSource.HOSTILE,
				0.46f, 0.90f
			);
			tracker.shriekCooldown = 80;
		}
	}

	private static void despawnHollow(ServerLevel level, ServerPlayer player, Mob hollow, boolean burnedByLight) {
		if (burnedByLight) {
			level.playSound(
				null, hollow.getX(), hollow.getY() + 1.3, hollow.getZ(),
				NocturneSounds.HOLLOW_SHRIEK, SoundSource.HOSTILE,
				0.42f, 1.25f
			);
			level.sendParticles(
				ParticleTypes.LARGE_SMOKE,
				hollow.getX(), hollow.getY() + 1.1, hollow.getZ(),
				22, 0.4, 0.8, 0.4, 0.03
			);
		}
		hollow.discard();
		activeByPlayer.remove(player.getUUID());
		spawnCooldownByPlayer.put(player.getUUID(), 1800 + level.getRandom().nextInt(1400));
	}

	public static int clearPlayerHollow(ServerLevel level, ServerPlayer player) {
		int removed = 0;
		HollowTracker tracker = activeByPlayer.remove(player.getUUID());
		if (tracker != null) {
			Entity e = level.getEntity(tracker.hollowId);
			if (e != null) {
				e.discard();
				removed++;
			}
		}
		List<Mob> orphans = level.getEntitiesOfClass(
			Mob.class,
			player.getBoundingBox().inflate(64.0),
			m -> m.hasCustomName() && HOLLOW_NAME.equals(m.getCustomName().getString())
		);
		for (Mob orphan : orphans) {
			orphan.discard();
			removed++;
		}
		spawnCooldownByPlayer.put(player.getUUID(), 1200);
		return removed;
	}

	public static String getStatusText(ServerLevel level, ServerPlayer player) {
		HollowTracker tracker = activeByPlayer.get(player.getUUID());
		if (tracker == null) {
			int cdSec = spawnCooldownByPlayer.getOrDefault(player.getUUID(), 0) / 20;
			return "[Hollow] None active. Next prowl check in ~" + cdSec + "s.";
		}
		Entity e = level.getEntity(tracker.hollowId);
		if (!(e instanceof Mob hollow) || !hollow.isAlive()) {
			return "[Hollow] Faded into the dark.";
		}
		int dist = (int) Math.round(Math.sqrt(hollow.distanceToSqr(player)));
		return "[Hollow] State: " + tracker.state.name() + " | Distance: " + dist + " blocks.";
	}
}
