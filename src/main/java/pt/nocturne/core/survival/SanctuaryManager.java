package pt.nocturne.core.survival;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.event.NocturneSharedState;
import pt.nocturne.core.registry.NocturneSounds;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class SanctuaryManager {
	private static final int SANCTUARY_DURATION_TICKS = 20 * 300; // 5 minutes of safe power
	private static final double SAFE_RADIUS = 20.0;

	private static final class ActiveSanctuary {
		final BlockPos pos;
		int ticksLeft;

		ActiveSanctuary(BlockPos pos, int ticksLeft) {
			this.pos = pos.immutable();
			this.ticksLeft = ticksLeft;
		}
	}

	private static final Map<BlockPos, ActiveSanctuary> activeSanctuaries = new HashMap<>();
	private static int tickCounter = 0;

	private SanctuaryManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SanctuaryManager::onServerTick);
	}

	public static void activateSanctuary(ServerLevel level, BlockPos genPos, ServerPlayer activator) {
		BlockPos key = genPos.immutable();
		activeSanctuaries.put(key, new ActiveSanctuary(key, SANCTUARY_DURATION_TICKS));

		// Illuminate generator beacon with warm lantern above it
		if (level.getBlockState(key.above()).isAir()) {
			level.setBlock(key.above(), Blocks.LANTERN.defaultBlockState(), 3);
		}

		level.playSound(
			null, key.getX() + 0.5, key.getY() + 1.0, key.getZ() + 0.5,
			NocturneSounds.GENERATOR_START, SoundSource.BLOCKS,
			0.95f, 1.0f
		);
		level.sendParticles(
			ParticleTypes.FLAME,
			key.getX() + 0.5, key.getY() + 1.3, key.getZ() + 0.5,
			16, 0.4, 0.4, 0.4, 0.03
		);

		if (activator != null) {
			activator.sendSystemMessage(
				Component.literal("[Sanctuary] Generator roaring to life! 20m safe zone active for 5 minutes — horrors are repelled here."),
				false
			);
		}
	}

	public static void placeGeneratorAt(ServerLevel level, BlockPos pos) {
		level.setBlock(pos, Blocks.BLAST_FURNACE.defaultBlockState(), 3);
		level.setBlock(pos.above(), Blocks.IRON_BARS.defaultBlockState(), 3);
	}

	public static boolean isPosInSanctuary(BlockPos pos) {
		for (ActiveSanctuary s : activeSanctuaries.values()) {
			if (s.pos.distSqr(pos) <= SAFE_RADIUS * SAFE_RADIUS) {
				return true;
			}
		}
		return false;
	}

	public static String getStatusText() {
		if (activeSanctuaries.isEmpty()) {
			return "[Sanctuary] No active generators running.";
		}
		return "[Sanctuary] Active powered safe zones: " + activeSanctuaries.size();
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;

		// Decrement sanctuary timers & repel hostiles
		Iterator<Map.Entry<BlockPos, ActiveSanctuary>> it = activeSanctuaries.entrySet().iterator();
		while (it.hasNext()) {
			ActiveSanctuary s = it.next().getValue();
			s.ticksLeft--;
			if (s.ticksLeft <= 0) {
				it.remove();
				continue;
			}

			if (tickCounter % 10 == 0) {
				for (ServerLevel level : server.getAllLevels()) {
					if (!level.getBlockState(s.pos).is(Blocks.BLAST_FURNACE)) continue;

					level.sendParticles(
						ParticleTypes.SMOKE,
						s.pos.getX() + 0.5, s.pos.getY() + 1.4, s.pos.getZ() + 0.5,
						2, 0.18, 0.25, 0.18, 0.015
					);

					AABB zone = new AABB(s.pos).inflate(SAFE_RADIUS);
					List<Mob> hostiles = level.getEntitiesOfClass(
						Mob.class, zone, m -> m.isAlive() && !m.getType().getCategory().isFriendly()
					);
					for (Mob mob : hostiles) {
						Vec3 away = mob.position().subtract(s.pos.getX() + 0.5, mob.getY(), s.pos.getZ() + 0.5);
						away = new Vec3(away.x, 0.0, away.z);
						if (away.lengthSqr() > 0.01) {
							away = away.normalize();
							mob.setTarget(null);
							mob.getNavigation().moveTo(mob.getX() + away.x * 8.0, mob.getY(), mob.getZ() + away.z * 8.0, 1.25);
						}
					}
				}
			}
		}

		if (tickCounter % 10 == 0) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				boolean safe = isPosInSanctuary(player.blockPosition());
				NocturneSharedState.setPlayerInSanctuary(player.getUUID(), safe);
			}
		}
	}
}
