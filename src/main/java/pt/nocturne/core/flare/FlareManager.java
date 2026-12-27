package pt.nocturne.core.flare;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.registry.NocturneItems;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class FlareManager {
	private static final Map<ResourceKey<Level>, Map<BlockPos, Integer>> activeLightBlocks = new HashMap<>();
	private static int tickCounter = 0;

	private FlareManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(FlareManager::onServerTick);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		boolean oneSecond = (tickCounter % 20 == 0);
		boolean flameTick = (tickCounter % 4 == 0);
		boolean smokeTick = (tickCounter % 8 == 0);

		Set<UUID> processedFlareEntities = new HashSet<>();

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel serverLevel)) {
				continue;
			}

			// 1. Burn flares held in either hand (particles offset to hand side so crosshair stays 100% clear)
			for (InteractionHand hand : InteractionHand.values()) {
				ItemStack stack = player.getItemInHand(hand);
				if (!stack.is(NocturneItems.FLARE_LIT)) {
					continue;
				}

				if (flameTick || smokeTick) {
					Vec3 look = player.getLookAngle().normalize();
					Vec3 horizForward = new Vec3(look.x, 0.0, look.z);
					if (horizForward.lengthSqr() < 0.001) {
						horizForward = new Vec3(0.0, 0.0, 1.0);
					}
					horizForward = horizForward.normalize();
					// Cross product gives player's right vector; invert for offhand
					Vec3 right = new Vec3(-horizForward.z, 0.0, horizForward.x);
					double sideSign = (hand == InteractionHand.MAIN_HAND) ? 1.0 : -1.0;

					double px = player.getX() + look.x * 0.65 + right.x * (0.42 * sideSign);
					double py = player.getEyeY() - 0.34 + look.y * 0.35;
					double pz = player.getZ() + look.z * 0.65 + right.z * (0.42 * sideSign);

					if (flameTick) {
						serverLevel.sendParticles(ParticleTypes.FLAME, px, py, pz, 1, 0.02, 0.02, 0.02, 0.008);
					}
					if (smokeTick) {
						serverLevel.sendParticles(ParticleTypes.SMOKE, px, py + 0.12, pz, 1, 0.03, 0.04, 0.03, 0.012);
					}
				}

				if (oneSecond) {
					int nextDamage = stack.getDamageValue() + 1;
					if (nextDamage >= stack.getMaxDamage()) {
						player.setItemInHand(hand, ItemStack.EMPTY);
						serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
							SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.65f, 1.25f);
						player.sendSystemMessage(Component.literal("[Flare] Burned out."), true);
					} else {
						stack.setDamageValue(nextDamage);
						if (tickCounter % 40 == 0) {
							serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
								SoundEvents.CAMPFIRE_CRACKLE, SoundSource.PLAYERS, 0.35f, 1.55f);
						}
					}
				}
			}

			// 2. Track thrown/dropped lit flares on the ground (clean flame & drifting smoke)
			List<ItemEntity> groundFlares = serverLevel.getEntitiesOfClass(
				ItemEntity.class,
				player.getBoundingBox().inflate(48.0),
				entity -> entity.isAlive() && entity.getItem().is(NocturneItems.FLARE_LIT)
			);

			for (ItemEntity flareEntity : groundFlares) {
				if (!processedFlareEntities.add(flareEntity.getUUID())) {
					continue;
				}

				ItemStack stack = flareEntity.getItem();
				BlockPos pos = flareEntity.blockPosition();
				placeOrRefreshLight(serverLevel, pos);

				if (flameTick) {
					serverLevel.sendParticles(
						ParticleTypes.FLAME,
						flareEntity.getX(), flareEntity.getY() + 0.16, flareEntity.getZ(),
						2, 0.04, 0.06, 0.04, 0.015
					);
				}
				if (smokeTick) {
					serverLevel.sendParticles(
						ParticleTypes.SMOKE,
						flareEntity.getX(), flareEntity.getY() + 0.24, flareEntity.getZ(),
						2, 0.07, 0.12, 0.07, 0.018
					);
				}

				if (oneSecond) {
					int nextDamage = stack.getDamageValue() + 1;
					if (nextDamage >= stack.getMaxDamage()) {
						serverLevel.playSound(null, flareEntity.getX(), flareEntity.getY(), flareEntity.getZ(),
							SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.70f, 1.15f);
						serverLevel.sendParticles(
							ParticleTypes.SMOKE,
							flareEntity.getX(), flareEntity.getY() + 0.2, flareEntity.getZ(),
							6, 0.12, 0.12, 0.12, 0.02
						);
						flareEntity.discard();
					} else {
						stack.setDamageValue(nextDamage);
						if (tickCounter % 40 == 0) {
							serverLevel.playSound(null, flareEntity.getX(), flareEntity.getY(), flareEntity.getZ(),
								SoundEvents.CAMPFIRE_CRACKLE, SoundSource.NEUTRAL, 0.55f, 1.45f);
						}
					}
				}
			}
		}

		decayExpiredLights(server);
	}

	private static void placeOrRefreshLight(ServerLevel level, BlockPos pos) {
		BlockState current = level.getBlockState(pos);
		if (current.isAir()) {
			BlockState lightState = Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, 13);
			level.setBlock(pos, lightState, 3);
			activeLightBlocks
				.computeIfAbsent(level.dimension(), k -> new HashMap<>())
				.put(pos.immutable(), 8);
		} else if (current.is(Blocks.LIGHT)) {
			activeLightBlocks
				.computeIfAbsent(level.dimension(), k -> new HashMap<>())
				.put(pos.immutable(), 8);
		}
	}

	private static void decayExpiredLights(MinecraftServer server) {
		for (Map.Entry<ResourceKey<Level>, Map<BlockPos, Integer>> dimEntry : activeLightBlocks.entrySet()) {
			ServerLevel level = server.getLevel(dimEntry.getKey());
			if (level == null) {
				continue;
			}
			Iterator<Map.Entry<BlockPos, Integer>> it = dimEntry.getValue().entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<BlockPos, Integer> entry = it.next();
				int ttl = entry.getValue() - 1;
				if (ttl <= 0) {
					BlockPos pos = entry.getKey();
					if (level.getBlockState(pos).is(Blocks.LIGHT)) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
					}
					it.remove();
				} else {
					entry.setValue(ttl);
				}
			}
		}
	}
}
