package pt.nocturne.core.survival;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class Tier2GearManager {
	private static final class ActiveLure {
		final ServerLevel level;
		final Vec3 pos;
		int ticksLeft;

		ActiveLure(ServerLevel level, Vec3 pos, int ticksLeft) {
			this.level = level;
			this.pos = pos;
			this.ticksLeft = ticksLeft;
		}
	}

	private static final List<ActiveLure> activeLures = new ArrayList<>();
	private static int tickCounter = 0;

	private Tier2GearManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Tier2GearManager::onServerTick);
	}

	public static void deploySoundLure(ServerLevel level, Vec3 rawPos, ServerPlayer owner) {
		int tx = (int) Math.floor(rawPos.x);
		int tz = (int) Math.floor(rawPos.z);
		int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
		double y = (Math.abs(sy - owner.getY()) <= 6) ? sy + 0.3 : owner.getY() + 0.3;
		Vec3 finalPos = new Vec3(tx + 0.5, y, tz + 0.5);
		activeLures.add(new ActiveLure(level, finalPos, 400)); // 20 seconds
		level.playSound(null, finalPos.x, finalPos.y, finalPos.z, NocturneSounds.DECOY_PING, SoundSource.PLAYERS, 1.0f, 1.0f);
	}

	public static boolean hasActiveFlashlight(ServerPlayer player) {
		return player.getMainHandItem().is(NocturneItems.FLASHLIGHT_ON)
			|| player.getOffhandItem().is(NocturneItems.FLASHLIGHT_ON)
			|| player.getMainHandItem().is(NocturneItems.MILITARY_FLASHLIGHT_ON)
			|| player.getOffhandItem().is(NocturneItems.MILITARY_FLASHLIGHT_ON);
	}

	public static boolean hasActiveFlare(ServerPlayer player) {
		return player.getMainHandItem().is(NocturneItems.FLARE_LIT)
			|| player.getOffhandItem().is(NocturneItems.FLARE_LIT)
			|| player.getMainHandItem().is(NocturneItems.MAGNESIUM_FLARE_LIT)
			|| player.getOffhandItem().is(NocturneItems.MAGNESIUM_FLARE_LIT);
	}

	public static boolean isNearAnyLitFlare(ServerLevel level, Mob mob, double radius) {
		return !level.getEntitiesOfClass(
			ItemEntity.class,
			mob.getBoundingBox().inflate(radius),
			i -> i.isAlive() && (i.getItem().is(NocturneItems.FLARE_LIT) || i.getItem().is(NocturneItems.MAGNESIUM_FLARE_LIT))
		).isEmpty();
	}

	public static boolean isNearMagnesiumFlare(ServerLevel level, Mob mob, double radius) {
		return !level.getEntitiesOfClass(
			ItemEntity.class,
			mob.getBoundingBox().inflate(radius),
			i -> i.isAlive() && i.getItem().is(NocturneItems.MAGNESIUM_FLARE_LIT)
		).isEmpty();
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;

		// 1. Tick Military Flashlight battery drain & Held Magnesium Flares
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) continue;

			for (InteractionHand hand : InteractionHand.values()) {
				ItemStack stack = player.getItemInHand(hand);

				// Military Flashlight drain (1 durability/second, immune to EMP!)
				if (stack.is(NocturneItems.MILITARY_FLASHLIGHT_ON) && tickCounter % 20 == 0 && !player.isCreative()) {
					int nextDmg = stack.getDamageValue() + 1;
					if (nextDmg >= stack.getMaxDamage() - 1) {
						ItemStack off = new ItemStack(NocturneItems.MILITARY_FLASHLIGHT_OFF);
						off.setDamageValue(stack.getMaxDamage() - 1);
						player.setItemInHand(hand, off);
					} else {
						stack.setDamageValue(nextDmg);
					}
				}

				// Held Magnesium Flare burn & dazzling particles
				if (stack.is(NocturneItems.MAGNESIUM_FLARE_LIT)) {
					if (tickCounter % 4 == 0) {
						level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1.25, player.getZ(), 2, 0.25, 0.25, 0.25, 0.02);
						level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 1.35, player.getZ(), 1, 0.15, 0.2, 0.15, 0.01);
					}
					if (tickCounter % 20 == 0) {
						int nextDmg = stack.getDamageValue() + 1;
						if (nextDmg >= stack.getMaxDamage()) {
							player.setItemInHand(hand, ItemStack.EMPTY);
						} else {
							stack.setDamageValue(nextDmg);
						}
					}
				}
			}

			// 2. Ground Magnesium Flares: emit intense sparks & STUN/REPEL nearby hostiles & bosses!
			if (tickCounter % 5 == 0) {
				List<ItemEntity> groundMags = level.getEntitiesOfClass(
					ItemEntity.class,
					player.getBoundingBox().inflate(36.0),
					e -> e.isAlive() && e.getItem().is(NocturneItems.MAGNESIUM_FLARE_LIT)
				);
				for (ItemEntity mag : groundMags) {
					level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mag.getX(), mag.getY() + 0.3, mag.getZ(), 4, 0.25, 0.25, 0.25, 0.03);
					level.sendParticles(ParticleTypes.SMOKE, mag.getX(), mag.getY() + 0.4, mag.getZ(), 2, 0.2, 0.35, 0.2, 0.015);

					// Stun & push back hostiles within 9.5 blocks (even slows Bell-Ringer!)
					List<Mob> stunned = level.getEntitiesOfClass(
						Mob.class, mag.getBoundingBox().inflate(9.5),
						m -> m.isAlive() && (!m.getType().getCategory().isFriendly() || m.hasCustomName())
					);
					for (Mob m : stunned) {
						Vec3 vel = m.getDeltaMovement();
						m.setDeltaMovement(new Vec3(vel.x * 0.25, vel.y, vel.z * 0.25));
						Vec3 away = m.position().subtract(mag.position());
						away = new Vec3(away.x, 0.0, away.z);
						if (away.lengthSqr() > 0.01) {
							away = away.normalize();
							m.getNavigation().moveTo(m.getX() + away.x * 7.0, m.getY(), m.getZ() + away.z * 7.0, 1.15);
						}
					}

					if (tickCounter % 20 == 0) {
						ItemStack s = mag.getItem();
						int nextDmg = s.getDamageValue() + 1;
						if (nextDmg >= s.getMaxDamage()) {
							mag.discard();
						} else {
							s.setDamageValue(nextDmg);
						}
					}
				}
			}
		}

		// 3. Tick Active Acoustic Sound Lures (pulls predators away from players!)
		Iterator<ActiveLure> it = activeLures.iterator();
		while (it.hasNext()) {
			ActiveLure lure = it.next();
			lure.ticksLeft--;
			if (lure.ticksLeft <= 0) {
				it.remove();
				continue;
			}
			if (lure.ticksLeft % 25 == 0) {
				lure.level.playSound(null, lure.pos.x, lure.pos.y, lure.pos.z, NocturneSounds.DECOY_PING, SoundSource.PLAYERS, 0.95f, 1.0f);
				lure.level.sendParticles(ParticleTypes.SOUL, lure.pos.x, lure.pos.y + 0.3, lure.pos.z, 6, 0.3, 0.4, 0.3, 0.02);

				AABB pullZone = new AABB(lure.pos.x - 30, lure.pos.y - 12, lure.pos.z - 30, lure.pos.x + 30, lure.pos.y + 12, lure.pos.z + 30);
				List<Mob> lured = lure.level.getEntitiesOfClass(
					Mob.class, pullZone,
					m -> m.isAlive() && !m.getType().getCategory().isFriendly()
				);
				for (Mob mob : lured) {
					mob.setTarget(null);
					mob.getNavigation().moveTo(lure.pos.x, lure.pos.y, lure.pos.z, 1.30);
				}
			}
		}
	}
}
