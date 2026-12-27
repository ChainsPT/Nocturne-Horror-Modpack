package pt.nocturne.core.structure;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class StructureManager {
	public enum RuinType {
		LIGHTHOUSE("Ruined Fog Lighthouse"),
		CHAPEL("Abandoned Brennenburg Chapel"),
		BUNKER("Forgotten Watchpost Bunker"),
		SANATORIUM("Brookhaven Abandoned Sanatorium"),
		MANOR("Brennenburg Decayed Manor"),
		CEMETERY("Ashen Fog Cemetery & Crypt"),
		CABIN("Forsaken Woodsman's Cabin");

		public final String displayName;

		RuinType(String displayName) {
			this.displayName = displayName;
		}
	}

	public record PlacedRuin(RuinType type, BlockPos origin) {
	}

	private static final int REGION_SIZE = 190;
	private static final Set<Long> visitedRegions = new HashSet<>();
	private static final List<PlacedRuin> placedRuins = new ArrayList<>();
	private static final Map<UUID, Set<BlockPos>> playerEnteredRuins = new HashMap<>();
	private static int tickCounter = 0;

	private StructureManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(StructureManager::onServerTick);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		if (tickCounter % 40 != 0) {
			return;
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) {
				continue;
			}

			checkRegionGeneration(level, player);

			Set<BlockPos> entered = playerEnteredRuins.computeIfAbsent(player.getUUID(), k -> new HashSet<>());
			for (PlacedRuin ruin : placedRuins) {
				if (!entered.contains(ruin.origin()) && player.blockPosition().distSqr(ruin.origin()) <= 18.0 * 18.0) {
					entered.add(ruin.origin());
					level.playSound(
						null, player.getX(), player.getY(), player.getZ(),
						NocturneSounds.OTHERWORLD_DRONE, SoundSource.AMBIENT,
						0.24f, 0.90f
					);
				}
			}
		}
	}

	private static void checkRegionGeneration(ServerLevel level, ServerPlayer player) {
		int px = player.blockPosition().getX();
		int pz = player.blockPosition().getZ();

		if (Math.abs(px) < 85 && Math.abs(pz) < 85) {
			return;
		}

		int rx = Math.floorDiv(px, REGION_SIZE);
		int rz = Math.floorDiv(pz, REGION_SIZE);
		long regionKey = (((long) rx) << 32) ^ (rz & 0xffffffffL);

		if (!visitedRegions.add(regionKey)) {
			return;
		}

		Random regionRand = new Random(regionKey * 341873128712L + 132897987541L);
		if (regionRand.nextFloat() > 0.72f) {
			return;
		}

		Vec3 look = player.getLookAngle();
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (forward.lengthSqr() < 0.001) {
			forward = new Vec3(1.0, 0.0, 0.0);
		}
		forward = forward.normalize();

		int dist = 36 + regionRand.nextInt(18);
		int tx = px + (int) Math.round(forward.x * dist) + regionRand.nextInt(17) - 8;
		int tz = pz + (int) Math.round(forward.z * dist) + regionRand.nextInt(17) - 8;

		int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
		BlockPos origin = new BlockPos(tx, surfaceY, tz);

		if (!level.getFluidState(origin.below()).isEmpty() || !level.getFluidState(origin).isEmpty()) {
			return;
		}
		if (surfaceY < 58 || surfaceY > 125) {
			return;
		}

		RuinType[] types = RuinType.values();
		RuinType chosen = types[regionRand.nextInt(types.length)];
		buildRuin(level, origin, chosen, regionRand);
	}

	public static BlockPos spawnRuinAhead(ServerLevel level, ServerPlayer player, RuinType type) {
		Vec3 look = player.getLookAngle();
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (forward.lengthSqr() < 0.001) {
			forward = new Vec3(0.0, 0.0, 1.0);
		}
		forward = forward.normalize();

		int dist = switch (type) {
			case SANATORIUM, MANOR, CEMETERY -> 22;
			case CHAPEL -> 18;
			default -> 15;
		};

		int tx = (int) Math.floor(player.getX() + forward.x * dist);
		int tz = (int) Math.floor(player.getZ() + forward.z * dist);
		int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
		BlockPos origin = new BlockPos(tx, surfaceY, tz);

		Random rand = new Random(tx * 73856093L ^ tz * 19349663L ^ System.nanoTime());
		buildRuin(level, origin, type, rand);
		return origin;
	}

	public static List<PlacedRuin> getPlacedRuins() {
		return placedRuins;
	}

	private static void buildRuin(ServerLevel level, BlockPos origin, RuinType type, Random rand) {
		switch (type) {
			case LIGHTHOUSE -> buildLighthouse(level, origin, rand);
			case CHAPEL -> buildChapel(level, origin, rand);
			case BUNKER -> buildBunker(level, origin, rand);
			case SANATORIUM -> buildSanatorium(level, origin, rand);
			case MANOR -> buildManor(level, origin, rand);
			case CEMETERY -> buildCemetery(level, origin, rand);
			case CABIN -> buildCabin(level, origin, rand);
		}
		placedRuins.add(new PlacedRuin(type, origin.immutable()));
	}

	private static BlockState blockById(String name, BlockState fallback) {
		return BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("minecraft", name))
			.map(Block::defaultBlockState)
			.orElse(fallback);
	}

	private static BlockState crimsonCarpetBlock() {
		return blockById("red_wool", Blocks.DARK_OAK_PLANKS.defaultBlockState());
	}

	private static BlockState weatheredCotBlock() {
		return blockById("gray_wool", Blocks.POLISHED_ANDESITE.defaultBlockState());
	}

	private static BlockState weatheredStone(Random rand) {
		int r = rand.nextInt(10);
		if (r < 4) return Blocks.STONE_BRICKS.defaultBlockState();
		if (r < 7) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
		if (r < 9) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
		return Blocks.COBBLESTONE.defaultBlockState();
	}

	private static BlockState weatheredDeepslate(Random rand) {
		int r = rand.nextInt(10);
		if (r < 5) return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
		if (r < 8) return Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
		return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
	}

	private static BlockState hospitalWall(Random rand) {
		int r = rand.nextInt(10);
		if (r < 5) return blockById("white_terracotta", Blocks.POLISHED_ANDESITE.defaultBlockState());
		if (r < 8) return blockById("light_gray_terracotta", Blocks.STONE_BRICKS.defaultBlockState());
		return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
	}

	private static void buildFoundation(ServerLevel level, BlockPos origin, int minX, int maxX, int minZ, int maxZ, Random rand) {
		for (int dx = minX; dx <= maxX; dx++) {
			for (int dz = minZ; dz <= maxZ; dz++) {
				for (int dy = -1; dy >= -6; dy--) {
					BlockPos p = origin.offset(dx, dy, dz);
					if (level.getBlockState(p).isAir() || !level.getFluidState(p).isEmpty()) {
						level.setBlock(p, weatheredDeepslate(rand), 3);
					} else {
						break;
					}
				}
			}
		}
	}

	// ---------------------------------------------------------
	// 1. RUINED FOG LIGHTHOUSE
	// ---------------------------------------------------------
	private static void buildLighthouse(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -4, 4, -4, 4, rand);

		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (Math.abs(dx) == 3 && Math.abs(dz) == 3) continue;
				level.setBlock(origin.offset(dx, 0, dz), weatheredDeepslate(rand), 3);
				for (int dy = 1; dy <= 16; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		for (int dy = 1; dy <= 13; dy++) {
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					if (Math.abs(dx) == 3 && Math.abs(dz) == 3) continue;
					boolean isWall = (Math.abs(dx) == 3 || Math.abs(dz) == 3 || (Math.abs(dx) == 2 && Math.abs(dz) == 2));
					if (!isWall) continue;
					if (dz == 3 && Math.abs(dx) <= 1 && dy <= 3) continue;

					if ((dy == 5 || dy == 9) && ((dx == 0 && Math.abs(dz) == 3) || (dz == 0 && Math.abs(dx) == 3))) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
						continue;
					}
					if (dy >= 10 && rand.nextFloat() < 0.14f) continue;

					BlockState mat = (dy <= 4) ? weatheredDeepslate(rand) : weatheredStone(rand);
					level.setBlock(origin.offset(dx, dy, dz), mat, 3);
				}
			}
		}

		int[][] spiral = {{1, 0}, {1, -1}, {0, -1}, {-1, -1}, {-1, 0}, {-1, 1}, {0, 1}, {1, 1}};
		for (int dy = 1; dy <= 12; dy++) {
			level.setBlock(origin.offset(0, dy, 0), Blocks.SPRUCE_LOG.defaultBlockState(), 3);
			int[] s = spiral[(dy - 1) % spiral.length];
			level.setBlock(origin.offset(s[0], dy, s[1]), Blocks.STONE_BRICK_SLAB.defaultBlockState(), 3);
		}

		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (dx == 0 && dz == 1) continue;
				level.setBlock(origin.offset(dx, 13, dz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
			}
		}
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (Math.abs(dx) == 3 && Math.abs(dz) == 3) continue;
				if (Math.abs(dx) == 3 || Math.abs(dz) == 3) {
					if (rand.nextFloat() < 0.72f) {
						level.setBlock(origin.offset(dx, 14, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
					}
				}
			}
		}

		level.setBlock(origin.offset(0, 14, 0), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 15, 0), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, 1, -1), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, 2, -1), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 3, -1), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, 14, 2), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(2, 1, -1), RuinType.LIGHTHOUSE, rand, false);
	}

	// ---------------------------------------------------------
	// 2. ABANDONED BRENNENBURG CHAPEL
	// ---------------------------------------------------------
	private static void buildChapel(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -5, 5, -6, 6, rand);

		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				BlockState floor = (Math.abs(dx) <= 1) ? weatheredDeepslate(rand) : weatheredStone(rand);
				level.setBlock(origin.offset(dx, 0, dz), floor, 3);
				for (int dy = 1; dy <= 9; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		for (int dy = 1; dy <= 6; dy++) {
			for (int dx = -5; dx <= 5; dx++) {
				for (int dz = -6; dz <= 6; dz++) {
					boolean isWall = (Math.abs(dx) == 5 || Math.abs(dz) == 6);
					if (!isWall) continue;
					if (dz == 6 && Math.abs(dx) <= 1 && dy <= 4) continue;
					if (Math.abs(dx) == 5 && (dz == -3 || dz == 0 || dz == 3) && dy >= 2 && dy <= 4) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
						continue;
					}
					if (dy >= 5 && rand.nextFloat() < 0.35f) continue;
					level.setBlock(origin.offset(dx, dy, dz), weatheredStone(rand), 3);
				}
			}
		}

		int[] pillarZ = {-4, 0, 4};
		for (int pz : pillarZ) {
			for (int dy = 1; dy <= 6; dy++) {
				level.setBlock(origin.offset(-3, dy, pz), weatheredDeepslate(rand), 3);
				level.setBlock(origin.offset(3, dy, pz), weatheredDeepslate(rand), 3);
			}
			for (int dx = -4; dx <= 4; dx++) {
				if (rand.nextFloat() < 0.70f) {
					level.setBlock(origin.offset(dx, 7, pz), Blocks.SPRUCE_LOG.defaultBlockState(), 3);
				}
			}
		}

		for (int pz = -1; pz <= 3; pz += 2) {
			level.setBlock(origin.offset(-2, 1, pz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
			level.setBlock(origin.offset(2, 1, pz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		}

		for (int dx = -2; dx <= 2; dx++) {
			level.setBlock(origin.offset(dx, 1, -4), weatheredDeepslate(rand), 3);
		}
		level.setBlock(origin.offset(-2, 2, -4), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 2, -4), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-4, 5, -5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(4, 5, -5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(-4, 4, 5), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(0, 2, -4), RuinType.CHAPEL, rand, false);
	}

	// ---------------------------------------------------------
	// 3. FORGOTTEN WATCHPOST BUNKER
	// ---------------------------------------------------------
	private static void buildBunker(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -4, 4, -4, 4, rand);

		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				for (int dy = -4; dy <= 3; dy++) {
					boolean isShell = (Math.abs(dx) == 4 || Math.abs(dz) == 4 || dy == -4 || dy == 3);
					if (dy >= 0 && Math.abs(dx) == 4 && Math.abs(dz) == 4) {
						level.setBlock(origin.offset(dx, dy, dz), weatheredDeepslate(rand), 3);
						continue;
					}
					if (isShell) {
						if (dz == 4 && Math.abs(dx) <= 1 && dy >= 1 && dy <= 2) {
							level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
						} else if (dy == 2 && (dx == -4 || dx == 4) && Math.abs(dz) <= 1) {
							level.setBlock(origin.offset(dx, dy, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
						} else if (dy == 3 && rand.nextFloat() < 0.12f) {
							level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
						} else {
							level.setBlock(origin.offset(dx, dy, dz), weatheredDeepslate(rand), 3);
						}
					} else {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
					}
				}
			}
		}

		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (dx == 0 && dz >= -2 && dz <= 1) continue;
				level.setBlock(origin.offset(dx, 0, dz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
			}
		}

		level.setBlock(origin.offset(0, 0, 1), Blocks.STONE_BRICK_SLAB.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, -1, 0), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, -2, -1), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, -3, -2), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);

		for (int dy = -3; dy <= -1; dy++) {
			level.setBlock(origin.offset(-2, dy, -1), Blocks.IRON_BARS.defaultBlockState(), 3);
			level.setBlock(origin.offset(-2, dy, 0), Blocks.IRON_BARS.defaultBlockState(), 3);
		}
		level.setBlock(origin.offset(2, -3, -2), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, -2, -2), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-3, -1, -3), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(3, 2, -3), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(2, -3, 2), RuinType.BUNKER, rand, false);
	}

	// ---------------------------------------------------------
	// 4. BROOKHAVEN ABANDONED SANATORIUM (Silent Hill Multi-Room Hospital Wing)
	// ---------------------------------------------------------
	private static void buildSanatorium(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -8, 8, -7, 7, rand);
		BlockState stainBlock = crimsonCarpetBlock();
		BlockState cotBlock = weatheredCotBlock();

		for (int dx = -8; dx <= 8; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				BlockState tile = ((dx + dz) & 1) == 0
					? Blocks.POLISHED_ANDESITE.defaultBlockState()
					: weatheredStone(rand);
				if (dx == 0 && (dz == -2 || dz == 2)) {
					tile = stainBlock;
				}
				level.setBlock(origin.offset(dx, 0, dz), tile, 3);
				for (int dy = 1; dy <= 7; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		for (int dy = 1; dy <= 5; dy++) {
			for (int dx = -8; dx <= 8; dx++) {
				for (int dz = -7; dz <= 7; dz++) {
					boolean isOuter = (Math.abs(dx) == 8 || Math.abs(dz) == 7);
					if (!isOuter) continue;

					if (dz == 7 && Math.abs(dx) <= 1 && dy <= 3) continue;

					if (dy >= 2 && dy <= 3 && ((Math.abs(dx) == 8 && (dz == -4 || dz == 0 || dz == 4))
						|| (Math.abs(dz) == 7 && (dx == -5 || dx == 5)))) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
						continue;
					}

					BlockState wall = (dy == 1) ? weatheredDeepslate(rand) : hospitalWall(rand);
					level.setBlock(origin.offset(dx, dy, dz), wall, 3);
				}
			}
		}

		for (int dx = -8; dx <= 8; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				if (rand.nextFloat() < 0.10f && Math.abs(dx) < 7 && Math.abs(dz) < 6) continue;
				level.setBlock(origin.offset(dx, 6, dz), weatheredDeepslate(rand), 3);
			}
		}

		for (int dz = -6; dz <= 4; dz++) {
			for (int dy = 1; dy <= 5; dy++) {
				boolean isDoorway = (dz == -4 || dz == 1) && dy <= 3;
				boolean isCellBars = (dz == -3 || dz == 2) && dy >= 2 && dy <= 3;
				if (!isDoorway) {
					BlockState w = isCellBars ? Blocks.IRON_BARS.defaultBlockState() : hospitalWall(rand);
					level.setBlock(origin.offset(-2, dy, dz), w, 3);
					level.setBlock(origin.offset(2, dy, dz), w, 3);
				}
			}
		}

		for (int dy = 1; dy <= 5; dy++) {
			for (int dx = -7; dx <= -3; dx++) {
				level.setBlock(origin.offset(dx, dy, -1), hospitalWall(rand), 3);
			}
			for (int dx = 3; dx <= 7; dx++) {
				level.setBlock(origin.offset(dx, dy, -1), hospitalWall(rand), 3);
			}
		}

		for (int dx = -6; dx <= -4; dx++) {
			level.setBlock(origin.offset(dx, 1, 5), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
		}
		level.setBlock(origin.offset(-5, 2, 5), Blocks.LANTERN.defaultBlockState(), 3);

		level.setBlock(origin.offset(-6, 1, -5), Blocks.BOOKSHELF.defaultBlockState(), 3);
		level.setBlock(origin.offset(-5, 1, -5), Blocks.BOOKSHELF.defaultBlockState(), 3);
		level.setBlock(origin.offset(-6, 2, -5), Blocks.BOOKSHELF.defaultBlockState(), 3);
		level.setBlock(origin.offset(6, 1, -5), Blocks.CAULDRON.defaultBlockState(), 3);
		level.setBlock(origin.offset(6, 1, 3), cotBlock, 3);
		level.setBlock(origin.offset(5, 1, 3), cotBlock, 3);
		level.setBlock(origin.offset(-6, 1, 2), cotBlock, 3);

		level.setBlock(origin.offset(0, 5, -5), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 5, 2), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-7, 4, -6), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(7, 4, -6), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(1, 4, -5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(-1, 4, 4), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(-6, 1, -3), RuinType.SANATORIUM, rand, false);
		placeLootChest(level, origin.offset(6, 1, -3), RuinType.SANATORIUM, rand, true);
	}

	// ---------------------------------------------------------
	// 5. BRENNENBURG DECAYED MANOR (Two-Story Amnesia Mansion + Cellar)
	// ---------------------------------------------------------
	private static void buildManor(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -7, 7, -6, 6, rand);
		BlockState carpet = crimsonCarpetBlock();

		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				for (int dy = -4; dy <= -1; dy++) {
					boolean shell = (Math.abs(dx) == 6 || Math.abs(dz) == 5 || dy == -4);
					level.setBlock(origin.offset(dx, dy, dz), shell ? weatheredDeepslate(rand) : Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				BlockState floor = (Math.abs(dx) <= 1 && dz >= -4 && dz <= 4)
					? carpet
					: Blocks.DARK_OAK_PLANKS.defaultBlockState();
				level.setBlock(origin.offset(dx, 0, dz), floor, 3);
				for (int dy = 1; dy <= 11; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		for (int dy = 1; dy <= 9; dy++) {
			for (int dx = -7; dx <= 7; dx++) {
				for (int dz = -6; dz <= 6; dz++) {
					boolean isWall = (Math.abs(dx) == 7 || Math.abs(dz) == 6);
					if (!isWall) continue;

					if (dz == 6 && Math.abs(dx) <= 1 && dy <= 3) continue;

					boolean isWindow = ((dy == 2 || dy == 3 || dy == 6 || dy == 7)
						&& ((Math.abs(dx) == 7 && (dz == -3 || dz == 0 || dz == 3))
						|| (Math.abs(dz) == 6 && (dx == -4 || dx == 4))));
					if (isWindow) {
						level.setBlock(origin.offset(dx, dy, dz), rand.nextFloat() < 0.35f ? Blocks.AIR.defaultBlockState() : Blocks.GLASS_PANE.defaultBlockState(), 3);
						continue;
					}

					boolean cornerPillar = (Math.abs(dx) == 7 && Math.abs(dz) == 6) || (Math.abs(dx) == 7 && dz == 0);
					BlockState mat = cornerPillar ? Blocks.DARK_OAK_LOG.defaultBlockState()
						: (dy <= 4 ? weatheredDeepslate(rand) : weatheredStone(rand));
					level.setBlock(origin.offset(dx, dy, dz), mat, 3);
				}
			}
		}

		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				if (Math.abs(dx) <= 2 && dz >= -1 && dz <= 4) continue;
				level.setBlock(origin.offset(dx, 5, dz), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
			}
		}

		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				if (rand.nextFloat() < 0.18f && Math.abs(dx) < 6 && Math.abs(dz) < 5) continue;
				level.setBlock(origin.offset(dx, 10, dz), weatheredDeepslate(rand), 3);
			}
		}

		for (int step = 1; step <= 4; step++) {
			level.setBlock(origin.offset(-5, step, 3 - step), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		}

		for (int dz = 1; dz <= 3; dz++) {
			level.setBlock(origin.offset(5, 0, dz), Blocks.AIR.defaultBlockState(), 3);
		}
		level.setBlock(origin.offset(5, -1, 2), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(5, -2, 1), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(5, -3, 0), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);

		for (int dx = -5; dx <= 5; dx += 2) {
			level.setBlock(origin.offset(dx, 6, -5), Blocks.BOOKSHELF.defaultBlockState(), 3);
			level.setBlock(origin.offset(dx, 7, -5), Blocks.BOOKSHELF.defaultBlockState(), 3);
		}
		level.setBlock(origin.offset(0, 1, -5), Blocks.CAMPFIRE.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, 2, -5), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 6, -4), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-4, -2, -3), Blocks.SOUL_LANTERN.defaultBlockState(), 3);

		for (int dy = -3; dy <= -1; dy++) {
			level.setBlock(origin.offset(0, dy, -2), Blocks.IRON_BARS.defaultBlockState(), 3);
			level.setBlock(origin.offset(-1, dy, -2), Blocks.IRON_BARS.defaultBlockState(), 3);
		}
		level.setBlock(origin.offset(-6, 8, -5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(6, 8, 5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(-5, -1, -4), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(-4, -3, -4), RuinType.MANOR, rand, false);
		placeLootChest(level, origin.offset(4, 6, -4), RuinType.MANOR, rand, true);
	}

	// ---------------------------------------------------------
	// 6. ASHEN FOG CEMETERY & UNDERGROUND CRYPT
	// ---------------------------------------------------------
	private static void buildCemetery(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -7, 7, -7, 7, rand);

		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				BlockState ground = (Math.abs(dx) <= 1 && dz >= -1)
					? Blocks.GRAVEL.defaultBlockState()
					: (rand.nextFloat() < 0.35f ? Blocks.COARSE_DIRT.defaultBlockState() : weatheredStone(rand));
				level.setBlock(origin.offset(dx, 0, dz), ground, 3);
				for (int dy = 1; dy <= 7; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}

				boolean border = (Math.abs(dx) == 7 || Math.abs(dz) == 7);
				if (border) {
					if (dz == 7 && Math.abs(dx) <= 1) continue;
					level.setBlock(origin.offset(dx, 1, dz), weatheredDeepslate(rand), 3);
					if (rand.nextFloat() < 0.72f) {
						level.setBlock(origin.offset(dx, 2, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
					}
				}
			}
		}

		for (int dy = 1; dy <= 3; dy++) {
			level.setBlock(origin.offset(-2, dy, 7), weatheredDeepslate(rand), 3);
			level.setBlock(origin.offset(2, dy, 7), weatheredDeepslate(rand), 3);
		}
		level.setBlock(origin.offset(-2, 4, 7), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 4, 7), Blocks.SOUL_LANTERN.defaultBlockState(), 3);

		int[] graveX = {-5, -3, 3, 5};
		int[] graveZ = {4, 1, -2};
		for (int gx : graveX) {
			for (int gz : graveZ) {
				if (rand.nextFloat() < 0.20f) continue;
				level.setBlock(origin.offset(gx, 0, gz), Blocks.SOUL_SAND.defaultBlockState(), 3);
				level.setBlock(origin.offset(gx, 1, gz - 1), weatheredStone(rand), 3);
				if (rand.nextFloat() < 0.65f) {
					level.setBlock(origin.offset(gx, 2, gz - 1), Blocks.STONE_BRICK_SLAB.defaultBlockState(), 3);
				}
			}
		}

		for (int dy = 1; dy <= 5; dy++) {
			level.setBlock(origin.offset(-5, dy, -5), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
		}
		level.setBlock(origin.offset(-4, 4, -5), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
		level.setBlock(origin.offset(-5, 5, -4), Blocks.COBWEB.defaultBlockState(), 3);

		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -6; dz <= -2; dz++) {
				for (int dy = 1; dy <= 4; dy++) {
					boolean shell = (Math.abs(dx) == 2 || dz == -6 || dz == -2 || dy == 4);
					if (dz == -2 && dx == 0 && dy <= 2) continue;
					if (shell) {
						level.setBlock(origin.offset(dx, dy, dz), weatheredDeepslate(rand), 3);
					}
				}
			}
		}

		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -6; dz <= -1; dz++) {
				for (int dy = -5; dy <= -1; dy++) {
					boolean shell = (Math.abs(dx) == 3 || dz == -6 || dz == -1 || dy == -5);
					level.setBlock(origin.offset(dx, dy, dz), shell ? weatheredDeepslate(rand) : Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}
		level.setBlock(origin.offset(0, 0, -3), Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 0, -4), Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, -1, -3), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, -2, -4), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, -3, -5), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);

		level.setBlock(origin.offset(-2, -3, -5), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, -3, -5), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, -2, -2), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(2, -4, -3), RuinType.CEMETERY, rand, false);
	}

	// ---------------------------------------------------------
	// 7. FORSAKEN WOODSMAN'S CABIN
	// ---------------------------------------------------------
	private static void buildCabin(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -4, 4, -4, 4, rand);

		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				level.setBlock(origin.offset(dx, 0, dz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
				for (int dy = 1; dy <= 7; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		for (int dy = 1; dy <= 4; dy++) {
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					boolean isWall = (Math.abs(dx) == 4 || Math.abs(dz) == 4);
					if (!isWall) continue;
					if (dz == 4 && dx == 0 && dy <= 2) continue;
					if (dy == 2 && ((Math.abs(dx) == 4 && dz == 0) || (dz == -4 && dx == 0))) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
						continue;
					}
					boolean corner = (Math.abs(dx) == 4 && Math.abs(dz) == 4);
					BlockState mat = corner ? Blocks.SPRUCE_LOG.defaultBlockState()
						: (dy == 1 ? weatheredStone(rand) : Blocks.DARK_OAK_PLANKS.defaultBlockState());
					level.setBlock(origin.offset(dx, dy, dz), mat, 3);
				}
			}
		}

		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				if (rand.nextFloat() < 0.14f && Math.abs(dx) < 3) continue;
				int roofY = (Math.abs(dx) <= 2) ? 6 : 5;
				level.setBlock(origin.offset(dx, roofY, dz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
			}
		}

		level.setBlock(origin.offset(0, 0, 0), crimsonCarpetBlock(), 3);
		level.setBlock(origin.offset(-3, 1, -3), Blocks.CAMPFIRE.defaultBlockState(), 3);
		level.setBlock(origin.offset(3, 1, -2), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(3, 2, -2), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-3, 4, 3), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(3, 4, -3), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(2, 1, -3), RuinType.CABIN, rand, false);
	}

	private static void placeLootChest(ServerLevel level, BlockPos pos, RuinType type, Random rand, boolean secondary) {
		level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
		if (!(level.getBlockEntity(pos) instanceof Container chest)) {
			return;
		}

		chest.setItem(2, new ItemStack(NocturneItems.BATTERY, 2 + rand.nextInt(3)));
		chest.setItem(4, new ItemStack(NocturneItems.FLARE, 2 + rand.nextInt(4)));
		chest.setItem(11, new ItemStack(Items.LANTERN, 1 + rand.nextInt(2)));
		chest.setItem(15, new ItemStack(Items.BREAD, 2 + rand.nextInt(3)));

		if (secondary) {
			chest.setItem(7, new ItemStack(NocturneItems.BATTERY, 2));
			chest.setItem(19, new ItemStack(Items.COOKED_BEEF, 2 + rand.nextInt(3)));
			chest.setItem(22, new ItemStack(Items.IRON_INGOT, 2 + rand.nextInt(4)));
			return;
		}

		switch (type) {
			case LIGHTHOUSE -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_LIGHTHOUSE));
				if (rand.nextFloat() < 0.65f) chest.setItem(6, new ItemStack(NocturneItems.POCKET_RADIO_OFF));
			}
			case CHAPEL -> {
				chest.setItem(12, new ItemStack(NocturneItems.NOTE_CHAPEL));
				chest.setItem(14, new ItemStack(NocturneItems.NOTE_HOLLOW));
				if (rand.nextFloat() < 0.55f) chest.setItem(6, new ItemStack(NocturneItems.FLASHLIGHT_OFF));
			}
			case BUNKER -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_RADIO));
				chest.setItem(6, new ItemStack(NocturneItems.POCKET_RADIO_OFF));
				chest.setItem(20, new ItemStack(NocturneItems.BATTERY, 2));
			}
			case SANATORIUM -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_SANATORIUM));
				chest.setItem(6, new ItemStack(NocturneItems.FLARE, 4));
				chest.setItem(20, new ItemStack(NocturneItems.FLASHLIGHT_OFF));
			}
			case MANOR -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_MANOR));
				chest.setItem(6, new ItemStack(NocturneItems.POCKET_RADIO_OFF));
				chest.setItem(20, new ItemStack(Items.LANTERN, 3));
			}
			case CEMETERY -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_CRYPT));
				chest.setItem(6, new ItemStack(NocturneItems.FLARE, 4));
				chest.setItem(20, new ItemStack(NocturneItems.BATTERY, 3));
			}
			case CABIN -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_CABIN));
				chest.setItem(6, new ItemStack(NocturneItems.BATTERY, 3));
				chest.setItem(20, new ItemStack(Items.COOKED_BEEF, 3));
			}
		}
	}
}
