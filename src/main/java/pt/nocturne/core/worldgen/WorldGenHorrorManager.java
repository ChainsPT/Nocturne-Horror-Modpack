package pt.nocturne.core.worldgen;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Random;
import java.util.Set;

public final class WorldGenHorrorManager {
	public enum LandmarkType {
		LAMP("Broken Fog Streetlamp"),
		GRAVE("Shallow Forest Grave"),
		WELL("Abandoned Stone Well"),
		BARRICADE("Collapsed Survivor Barricade"),
		DEADTREE("Withered Gnarled Dead Tree");

		public final String displayName;

		LandmarkType(String displayName) {
			this.displayName = displayName;
		}
	}

	private record ChunkTask(ServerLevel level, int chunkX, int chunkZ) {
	}

	private static boolean enabled = true;
	private static int tickCounter = 0;
	private static int transformedChunkCount = 0;

	private static final Set<Long> processedChunks = new HashSet<>();
	private static final Queue<ChunkTask> pendingChunks = new ArrayDeque<>();

	// Cached block sets resolved safely via BuiltInRegistries (100% MC 26.4.1 compatible)
	private static boolean blockSetsInitialized = false;
	private static final Set<Block> LEAF_BLOCKS = new HashSet<>();
	private static final Set<Block> FLOWER_AND_GRASS_BLOCKS = new HashSet<>();
	private static final Set<Block> NATURAL_GROUND_BLOCKS = new HashSet<>();

	private WorldGenHorrorManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WorldGenHorrorManager::onServerTick);
	}

	public static void setEnabled(boolean value) {
		enabled = value;
	}

	public static boolean isEnabled() {
		return enabled;
	}

	public static String getStatusText() {
		return "[WorldGen] Dark Blight: " + (enabled ? "ON" : "OFF")
			+ " | Corrupted Chunks: " + transformedChunkCount
			+ " | Queue: " + pendingChunks.size();
	}

	private static void initBlockSets() {
		if (blockSetsInitialized) return;
		blockSetsInitialized = true;

		String[] leaves = {
			"oak_leaves", "spruce_leaves", "birch_leaves", "jungle_leaves",
			"acacia_leaves", "dark_oak_leaves", "mangrove_leaves", "cherry_leaves",
			"azalea_leaves", "flowering_azalea_leaves", "pale_oak_leaves"
		};
		for (String id : leaves) {
			BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("minecraft", id)).ifPresent(LEAF_BLOCKS::add);
		}

		String[] flora = {
			"dandelion", "poppy", "blue_orchid", "allium", "azure_bluet",
			"red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy",
			"cornflower", "lily_of_the_valley", "sunflower", "lilac", "rose_bush", "peony",
			"pink_petals", "wildflowers", "short_grass", "tall_grass", "fern", "large_fern"
		};
		for (String id : flora) {
			BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("minecraft", id)).ifPresent(FLOWER_AND_GRASS_BLOCKS::add);
		}

		String[] ground = {"grass_block", "dirt", "sand", "clay"};
		for (String id : ground) {
			BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("minecraft", id)).ifPresent(NATURAL_GROUND_BLOCKS::add);
		}
	}

	private static BlockState blockById(String name, BlockState fallback) {
		return BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("minecraft", name))
			.map(Block::defaultBlockState)
			.orElse(fallback);
	}

	private static long chunkKey(int cx, int cz) {
		return (((long) cx) << 32) ^ (cz & 0xffffffffL);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		if (!enabled) return;

		initBlockSets();

		// Every 15 ticks, enqueue unexplored chunks within a 3-chunk radius around each player
		if (tickCounter % 15 == 0) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!(player.level() instanceof ServerLevel level)) continue;
				// Only blight the Overworld (avoid corrupting Nether/End)
				if (level.dimension() != Level.OVERWORLD) continue;

				int pcx = player.blockPosition().getX() >> 4;
				int pcz = player.blockPosition().getZ() >> 4;
				for (int dx = -3; dx <= 3; dx++) {
					for (int dz = -3; dz <= 3; dz++) {
						int cx = pcx + dx;
						int cz = pcz + dz;
						long key = chunkKey(cx, cz);
						if (processedChunks.add(key)) {
							pendingChunks.add(new ChunkTask(level, cx, cz));
						}
					}
				}
			}
		}

		// Process at most 1 chunk every 3 ticks so frame rate stays completely smooth
		if (tickCounter % 3 == 0 && !pendingChunks.isEmpty()) {
			ChunkTask task = pendingChunks.poll();
			if (task != null) {
				corruptChunk(task.level(), task.chunkX(), task.chunkZ());
			}
		}
	}

	public static int corruptAroundPlayerNow(ServerLevel level, ServerPlayer player) {
		initBlockSets();
		int pcx = player.blockPosition().getX() >> 4;
		int pcz = player.blockPosition().getZ() >> 4;
		int count = 0;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				int cx = pcx + dx;
				int cz = pcz + dz;
				processedChunks.add(chunkKey(cx, cz));
				corruptChunk(level, cx, cz);
				count++;
			}
		}
		return count;
	}

	private static void corruptChunk(ServerLevel level, int cx, int cz) {
		transformedChunkCount++;
		long seed = (((long) cx) * 341873128712L) ^ (((long) cz) * 132897987541L) ^ 0x5EED110L;
		Random rand = new Random(seed);

		int baseX = cx << 4;
		int baseZ = cz << 4;

		BlockState podzol = blockById("podzol", Blocks.COARSE_DIRT.defaultBlockState());
		BlockState mud = blockById("mud", Blocks.COARSE_DIRT.defaultBlockState());
		BlockState deadBush = blockById("dead_bush", Blocks.AIR.defaultBlockState());
		BlockState soulSoil = blockById("soul_soil", Blocks.SOUL_SAND.defaultBlockState());

		// 1. Progressive Ground Blight & Dying Foliage (checkerboard + noise patches across the chunk)
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int wx = baseX + lx;
				int wz = baseZ + lz;

				// Smooth organic blight noise so ash/dead patches look natural instead of random TV static
				double blight = 0.50
					+ 0.30 * Math.sin(wx * 0.085 + wz * 0.060)
					+ 0.20 * Math.cos(wx * 0.14 - wz * 0.12);

				int topSolidY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
				int topAnyY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, wx, wz);

				// Strip/wither tree canopy leaves in blighted pockets -> eerie skeletal Silent Hill forests!
				if (topAnyY > topSolidY + 1) {
					for (int y = topAnyY; y >= topSolidY; y--) {
						BlockPos lp = new BlockPos(wx, y, wz);
						BlockState ls = level.getBlockState(lp);
						if (LEAF_BLOCKS.contains(ls.getBlock())) {
							float stripChance = (blight > 0.55) ? 0.58f : 0.22f;
							if (rand.nextFloat() < stripChance) {
								// Occasional eerie cobweb left hanging in skeletal branches
								if (rand.nextFloat() < 0.035f) {
									level.setBlock(lp, Blocks.COBWEB.defaultBlockState(), 2);
								} else {
									level.setBlock(lp, Blocks.AIR.defaultBlockState(), 2);
								}
							}
						}
					}
				}

				BlockPos groundPos = new BlockPos(wx, topSolidY - 1, wz);
				BlockPos abovePos = new BlockPos(wx, topSolidY, wz);
				BlockState groundState = level.getBlockState(groundPos);
				BlockState aboveState = level.getBlockState(abovePos);

				// Skip water / structures / man-made blocks
				if (!level.getFluidState(groundPos).isEmpty() || !level.getFluidState(abovePos).isEmpty()) {
					continue;
				}

				// Remove cheerful colorful flowers -> replace some with withered dead bushes
				if (FLOWER_AND_GRASS_BLOCKS.contains(aboveState.getBlock())) {
					if (rand.nextFloat() < 0.65f) {
						if (rand.nextFloat() < 0.10f && !deadBush.isAir()) {
							level.setBlock(abovePos, deadBush, 2);
						} else {
							level.setBlock(abovePos, Blocks.AIR.defaultBlockState(), 2);
						}
					}
				}

				// Corrupt natural ground patches into damp ash, coarse dirt, podzol, mud & gravel
				if (NATURAL_GROUND_BLOCKS.contains(groundState.getBlock()) && blight > 0.44) {
					float r = rand.nextFloat();
					if (blight > 0.72 && r < 0.42f) {
						level.setBlock(groundPos, (r < 0.18f) ? Blocks.GRAVEL.defaultBlockState() : soulSoil, 2);
					} else if (r < 0.36f) {
						level.setBlock(groundPos, Blocks.COARSE_DIRT.defaultBlockState(), 2);
					} else if (r < 0.56f) {
						level.setBlock(groundPos, podzol, 2);
					} else if (r < 0.66f) {
						level.setBlock(groundPos, mud, 2);
					} else if (r < 0.71f) {
						level.setBlock(groundPos, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
					}
				}
			}
		}

		// 2. Scatter Haunting Micro-Landmarks (roughly 1 in every 4 chunks)
		if (rand.nextFloat() < 0.28f) {
			int mx = baseX + 4 + rand.nextInt(8);
			int mz = baseZ + 4 + rand.nextInt(8);
			int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, mx, mz);
			BlockPos spot = new BlockPos(mx, sy, mz);

			BlockState belowState = level.getBlockState(spot.below());
			boolean validSurface = NATURAL_GROUND_BLOCKS.contains(belowState.getBlock())
				|| belowState.is(Blocks.COARSE_DIRT)
				|| belowState.is(Blocks.GRAVEL);
			if (sy >= 60 && sy <= 120
				&& level.getFluidState(spot.below()).isEmpty()
				&& level.getFluidState(spot).isEmpty()
				&& validSurface) {

				LandmarkType[] types = LandmarkType.values();
				LandmarkType chosen = types[rand.nextInt(types.length)];
				placeLandmark(level, spot, chosen, rand);
			}
		}
	}

	public static BlockPos spawnLandmarkAhead(ServerLevel level, ServerPlayer player, LandmarkType type) {
		Vec3 look = player.getLookAngle();
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (forward.lengthSqr() < 0.001) {
			forward = new Vec3(0.0, 0.0, 1.0);
		}
		forward = forward.normalize();
		int tx = (int) Math.floor(player.getX() + forward.x * 8.0);
		int tz = (int) Math.floor(player.getZ() + forward.z * 8.0);
		int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
		BlockPos pos = new BlockPos(tx, sy, tz);
		placeLandmark(level, pos, type, new Random(System.nanoTime()));
		return pos;
	}

	private static void placeLandmark(ServerLevel level, BlockPos pos, LandmarkType type, Random rand) {
		BlockState chain = blockById("iron_chain", blockById("chain", Blocks.IRON_BARS.defaultBlockState()));
		BlockState wall = blockById("deepslate_brick_wall", blockById("stone_brick_wall", Blocks.IRON_BARS.defaultBlockState()));
		BlockState skull = blockById("skeleton_skull", Blocks.COBWEB.defaultBlockState());

		switch (type) {
			case LAMP -> {
				// Silent Hill rusted lonely streetlamp emerging from the fog
				level.setBlock(pos.below(), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
				level.setBlock(pos, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
				level.setBlock(pos.above(1), wall, 3);
				level.setBlock(pos.above(2), Blocks.IRON_BARS.defaultBlockState(), 3);
				level.setBlock(pos.above(3), Blocks.IRON_BARS.defaultBlockState(), 3);
				level.setBlock(pos.above(4), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
				level.setBlock(pos.offset(1, 4, 0), Blocks.IRON_BARS.defaultBlockState(), 3);
				// 60% dim flickering lantern, 40% broken dead chain
				if (rand.nextFloat() < 0.60f) {
					BlockState lamp = rand.nextFloat() < 0.30f
						? Blocks.SOUL_LANTERN.defaultBlockState()
						: Blocks.LANTERN.defaultBlockState();
					level.setBlock(pos.offset(1, 3, 0), lamp, 3);
				} else {
					level.setBlock(pos.offset(1, 3, 0), chain, 3);
				}
			}
			case GRAVE -> {
				// Lonely unmarked grave in the woods with weathered tombstone & soul sand
				level.setBlock(pos.below(), Blocks.SOUL_SAND.defaultBlockState(), 3);
				level.setBlock(pos.offset(0, -1, 1), Blocks.SOUL_SAND.defaultBlockState(), 3);
				level.setBlock(pos.offset(0, 0, -1), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 3);
				level.setBlock(pos.offset(0, 1, -1), Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 3);
				level.setBlock(pos.offset(0, 2, -1), Blocks.STONE_BRICK_SLAB.defaultBlockState(), 3);
				if (rand.nextFloat() < 0.35f) {
					level.setBlock(pos.offset(1, 0, -1), skull, 3);
				}
			}
			case WELL -> {
				// Eerie abandoned stone well dropping into pitch-black darkness
				for (int dx = -1; dx <= 1; dx++) {
					for (int dz = -1; dz <= 1; dz++) {
						boolean edge = (Math.abs(dx) == 1 || Math.abs(dz) == 1);
						for (int dy = -5; dy <= 0; dy++) {
							BlockPos p = pos.offset(dx, dy, dz);
							if (edge) {
								level.setBlock(p, (dy == 0) ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState(), 3);
							} else {
								level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
							}
						}
					}
				}
				// Iron bars partially covering the dark shaft + broken wooden roof frame
				level.setBlock(pos.offset(0, 0, 0), Blocks.IRON_BARS.defaultBlockState(), 3);
				level.setBlock(pos.offset(-1, 1, -1), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
				level.setBlock(pos.offset(-1, 2, -1), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
				level.setBlock(pos.offset(1, 1, 1), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
				level.setBlock(pos.offset(1, 2, 1), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
				level.setBlock(pos.offset(0, 2, 0), chain, 3);
				level.setBlock(pos.offset(0, 1, 0), chain, 3);
				level.setBlock(pos.offset(0, -5, 0), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
			}
			case BARRICADE -> {
				// Abandoned defensive barricade from fallen survivors
				for (int dx = -2; dx <= 2; dx++) {
					level.setBlock(pos.offset(dx, -1, 0), Blocks.GRAVEL.defaultBlockState(), 3);
					BlockState base = (Math.abs(dx) == 2) ? Blocks.SPRUCE_LOG.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
					level.setBlock(pos.offset(dx, 0, 0), base, 3);
					if (dx == -1 || dx == 1) {
						level.setBlock(pos.offset(dx, 1, 0), Blocks.IRON_BARS.defaultBlockState(), 3);
					}
				}
				level.setBlock(pos.offset(0, 0, -1), Blocks.COBWEB.defaultBlockState(), 3);
				level.setBlock(pos.offset(2, 1, 0), Blocks.LANTERN.defaultBlockState(), 3);
			}
			case DEADTREE -> {
				// Tall gnarled dead tree snag with hanging cobwebs & chains
				int h = 5 + rand.nextInt(4);
				for (int dy = 0; dy < h; dy++) {
					level.setBlock(pos.above(dy), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
				}
				level.setBlock(pos.offset(1, h - 2, 0), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
				level.setBlock(pos.offset(2, h - 1, 0), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
				level.setBlock(pos.offset(-1, h - 3, 1), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
				level.setBlock(pos.offset(2, h - 2, 0), chain, 3);
				level.setBlock(pos.offset(-1, h - 4, 1), Blocks.COBWEB.defaultBlockState(), 3);
				level.setBlock(pos.offset(1, 0, 1), Blocks.COARSE_DIRT.defaultBlockState(), 3);
			}
		}
	}
}
