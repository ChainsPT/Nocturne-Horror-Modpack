package pt.nocturne.core.weather;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class WeatherHorrorManager {
	private static int tickCounter = 0;

	private WeatherHorrorManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WeatherHorrorManager::onServerTick);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		// Check exposed torches once per second for zero performance impact
		if (tickCounter % 20 != 0) {
			return;
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) {
				continue;
			}
			if (!level.isRaining()) {
				continue;
			}

			BlockPos center = player.blockPosition();
			var rand = level.getRandom();
			int extinguishedThisTick = 0;

			// Sample a 12-block radius around the player for exposed outdoor torches
			for (int dx = -12; dx <= 12 && extinguishedThisTick < 2; dx++) {
				for (int dy = -5; dy <= 5 && extinguishedThisTick < 2; dy++) {
					for (int dz = -12; dz <= 12 && extinguishedThisTick < 2; dz++) {
						BlockPos pos = center.offset(dx, dy, dz);
						BlockState state = level.getBlockState(pos);
						if (!state.is(Blocks.TORCH) && !state.is(Blocks.WALL_TORCH)) {
							continue;
						}
						if (!level.isRainingAt(pos)) {
							continue;
						}

						// ~28% chance per second for an exposed torch to hiss out in the storm
						if (rand.nextFloat() < 0.28f) {
							level.destroyBlock(pos, true);
							level.playSound(
								null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
								SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS,
								0.55f, 1.35f + rand.nextFloat() * 0.25f
							);
							level.sendParticles(
								ParticleTypes.LARGE_SMOKE,
								pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
								5, 0.12, 0.15, 0.12, 0.015
							);
							extinguishedThisTick++;
						}
					}
				}
			}
		}
	}
}
