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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.campaign.CampaignManager;
import pt.nocturne.core.survival.SanctuaryManager;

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
		CABIN("Forsaken Woodsman's Cabin"),
		DOCK("Sunken Toluca Fog Dock & Boathouse"),
		MINE("Collapsed Mine Entrance & Shaft"),
		CHECKPOINT("Abandoned Quarantine Checkpoint"),
		RITUAL("Withered Monolith Ritual Clearing"),
		GHOSTTOWN("Silent Hollow Abandoned Ghost Town"),
		CATACOMBS("Brennenburg Underground Catacombs"),
		CLOCKTOWER("Ruined Gothic Clocktower"),
		CONVOY("Crashed Evacuation Convoy"),
		TOWER("Signal Hill Transmission Tower"),
		ORPHANAGE("Wish House Burned Orphanage"),
		STATION("Toluca Abandoned Train Station"),
		LAB("Subterranean Project Nocturne Lab");

		public final String displayName;

		RuinType(String displayName) {
			this.displayName = displayName;
		}
	}

	public record PlacedRuin(RuinType type, BlockPos origin) {
	}

	private static final int REGION_SIZE = 145;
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
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}

		int px = player.blockPosition().getX();
		int pz = player.blockPosition().getZ();

		if (Math.abs(px) < 65 && Math.abs(pz) < 65) {
			return;
		}

		int rx = Math.floorDiv(px, REGION_SIZE);
		int rz = Math.floorDiv(pz, REGION_SIZE);
		long regionKey = (((long) rx) << 32) ^ (rz & 0xffffffffL);

		if (!visitedRegions.add(regionKey)) {
			return;
		}

		Random regionRand = new Random(regionKey * 341873128712L + 132897987541L);
		if (regionRand.nextFloat() > 0.80f) {
			return;
		}

		Vec3 look = player.getLookAngle();
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (forward.lengthSqr() < 0.001) {
			forward = new Vec3(1.0, 0.0, 0.0);
		}
		forward = forward.normalize();

		int dist = 34 + regionRand.nextInt(18);
		int tx = px + (int) Math.round(forward.x * dist) + regionRand.nextInt(15) - 7;
		int tz = pz + (int) Math.round(forward.z * dist) + regionRand.nextInt(15) - 7;

		int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
		BlockPos origin = new BlockPos(tx, surfaceY, tz);

		if (!level.getFluidState(origin.below()).isEmpty() || !level.getFluidState(origin).isEmpty()) {
			return;
		}
		if (surfaceY < 58 || surfaceY > 130) {
			return;
		}

		RuinType chosen = chooseTerrainAwareRuin(level, origin, regionRand);
		buildRuin(level, origin, chosen, regionRand);
	}

	private static RuinType chooseTerrainAwareRuin(ServerLevel level, BlockPos origin, Random rand) {
		// Check if near shoreline / water
		int waterHits = 0;
		for (int dx = -12; dx <= 12; dx += 6) {
			for (int dz = -12; dz <= 12; dz += 6) {
				int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX() + dx, origin.getZ() + dz);
				if (!level.getFluidState(new BlockPos(origin.getX() + dx, sy - 1, origin.getZ() + dz)).isEmpty()) {
					waterHits++;
				}
			}
		}

		if (waterHits >= 3) {
			return rand.nextBoolean() ? RuinType.DOCK : RuinType.LIGHTHOUSE;
		}

		// High ridges / hills -> Mine, Bunker, Manor, Lighthouse
		if (origin.getY() >= 82) {
			RuinType[] highland = {RuinType.TOWER, RuinType.LAB, RuinType.MINE, RuinType.BUNKER, RuinType.MANOR, RuinType.LIGHTHOUSE, RuinType.RITUAL, RuinType.CLOCKTOWER, RuinType.CATACOMBS};
			return highland[rand.nextInt(highland.length)];
		}

		// Lowland / valleys / forests -> Sanatorium, Checkpoint, Cemetery, Chapel, Cabin, Ritual, Manor
		RuinType[] valley = {
			RuinType.GHOSTTOWN, RuinType.ORPHANAGE, RuinType.STATION, RuinType.LAB, RuinType.CATACOMBS, RuinType.CLOCKTOWER, RuinType.CONVOY,
			RuinType.SANATORIUM, RuinType.CHECKPOINT, RuinType.CEMETERY,
			RuinType.CHAPEL, RuinType.CABIN, RuinType.RITUAL, RuinType.MANOR, RuinType.MINE
		};
		return valley[rand.nextInt(valley.length)];
	}

	public static BlockPos spawnRuinAhead(ServerLevel level, ServerPlayer player, RuinType type) {
		Vec3 look = player.getLookAngle();
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (forward.lengthSqr() < 0.001) {
			forward = new Vec3(0.0, 0.0, 1.0);
		}
		forward = forward.normalize();

		int dist = switch (type) {
			case GHOSTTOWN -> 28;
			case SANATORIUM, MANOR, CEMETERY, CATACOMBS, CLOCKTOWER, CONVOY, TOWER, ORPHANAGE, STATION, LAB -> 22;
			case CHAPEL, CHECKPOINT, DOCK -> 18;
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
			case DOCK -> buildDock(level, origin, rand);
			case MINE -> buildMine(level, origin, rand);
			case CHECKPOINT -> buildCheckpoint(level, origin, rand);
			case RITUAL -> buildRitual(level, origin, rand);
			case GHOSTTOWN -> buildGhostTown(level, origin, rand);
			case CATACOMBS -> buildCatacombs(level, origin, rand);
			case CLOCKTOWER -> buildClocktower(level, origin, rand);
			case CONVOY -> buildConvoy(level, origin, rand);
			case TOWER -> buildTransmissionTower(level, origin, rand);
			case ORPHANAGE -> buildOrphanage(level, origin, rand);
			case STATION -> buildTrainStation(level, origin, rand);
			case LAB -> buildResearchLab(level, origin, rand);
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

	private static BlockState chainBlock() {
		return blockById("iron_chain", blockById("chain", Blocks.IRON_BARS.defaultBlockState()));
	}

	private static BlockState stoneWallBlock() {
		return blockById("deepslate_brick_wall", blockById("stone_brick_wall", Blocks.IRON_BARS.defaultBlockState()));
	}

	private static BlockState skullBlock() {
		return blockById("skeleton_skull", Blocks.COBWEB.defaultBlockState());
	}

	private static BlockState railBlock() {
		return blockById("rail", Blocks.STONE_BRICK_SLAB.defaultBlockState());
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

	private static void scatterRubbleAndPath(ServerLevel level, BlockPos origin, int radius, int doorZ, Random rand) {
		// Weathered gravel approach leading out of the entrance so ruins feel grounded in the world
		for (int step = 1; step <= 6; step++) {
			for (int dx = -1; dx <= 1; dx++) {
				if (rand.nextFloat() < 0.25f) continue;
				int wx = origin.getX() + dx;
				int wz = origin.getZ() + doorZ + step;
				int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
				BlockPos g = new BlockPos(wx, sy - 1, wz);
				if (Math.abs(sy - origin.getY()) <= 3 && level.getFluidState(g).isEmpty()) {
					BlockState p = rand.nextFloat() < 0.65f ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
					level.setBlock(g, p, 3);
				}
			}
		}

		for (int i = 0; i < 8; i++) {
			int dx = rand.nextInt(radius * 2 + 1) - radius;
			int dz = rand.nextInt(radius * 2 + 1) - radius;
			if (Math.abs(dx) < radius - 1 && Math.abs(dz) < radius - 1) continue;
			BlockPos base = origin.offset(dx, 0, dz);
			int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base.getX(), base.getZ());
			BlockPos p = new BlockPos(base.getX(), sy, base.getZ());
			if (Math.abs(sy - origin.getY()) <= 2 && level.getBlockState(p).isAir() && level.getFluidState(p.below()).isEmpty()) {
				BlockState rubble = rand.nextBoolean() ? Blocks.STONE_BRICK_SLAB.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
				level.setBlock(p, rubble, 3);
			}
		}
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
		BlockState wallTrim = stoneWallBlock();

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

		for (int dy = 1; dy <= 5; dy++) {
			level.setBlock(origin.offset(-3, dy, -2), wallTrim, 3);
			level.setBlock(origin.offset(3, dy, -2), wallTrim, 3);
			level.setBlock(origin.offset(-3, dy, 2), wallTrim, 3);
			level.setBlock(origin.offset(3, dy, 2), wallTrim, 3);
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
		scatterRubbleAndPath(level, origin, 5, 3, rand);
	}

	// ---------------------------------------------------------
	// 2. ABANDONED BRENNENBURG CHAPEL
	// ---------------------------------------------------------
	private static void buildChapel(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -5, 5, -6, 6, rand);
		BlockState chain = chainBlock();

		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				BlockState floor = (Math.abs(dx) <= 1) ? weatheredDeepslate(rand) : weatheredStone(rand);
				level.setBlock(origin.offset(dx, 0, dz), floor, 3);
				for (int dy = 1; dy <= 10; dy++) {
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

		for (int dy = 7; dy <= 9; dy++) {
			level.setBlock(origin.offset(-2, dy, 6), weatheredDeepslate(rand), 3);
			level.setBlock(origin.offset(2, dy, 6), weatheredDeepslate(rand), 3);
		}
		level.setBlock(origin.offset(0, 8, 6), chain, 3);
		level.setBlock(origin.offset(0, 7, 6), Blocks.SOUL_LANTERN.defaultBlockState(), 3);

		int[] pillarZ = {-4, 0, 4};
		for (int pz : pillarZ) {
			for (int dy = 1; dy <= 6; dy++) {
				level.setBlock(origin.offset(-3, dy, pz), weatheredDeepslate(rand), 3);
				level.setBlock(origin.offset(3, dy, pz), weatheredDeepslate(rand), 3);
			}
			for (int dx = -4; dx <= 4; dx++) {
				if (rand.nextFloat() < 0.72f) {
					level.setBlock(origin.offset(dx, 7, pz), Blocks.SPRUCE_LOG.defaultBlockState(), 3);
				}
			}
		}

		level.setBlock(origin.offset(0, 6, 0), chain, 3);
		level.setBlock(origin.offset(0, 5, 0), chain, 3);
		level.setBlock(origin.offset(0, 4, 0), Blocks.LANTERN.defaultBlockState(), 3);

		for (int pz = -1; pz <= 3; pz += 2) {
			level.setBlock(origin.offset(-2, 1, pz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
			level.setBlock(origin.offset(2, 1, pz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		}

		for (int dx = -2; dx <= 2; dx++) {
			level.setBlock(origin.offset(dx, 1, -4), weatheredDeepslate(rand), 3);
		}
		level.setBlock(origin.offset(-2, 2, -4), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 2, -4), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-1, 2, -4), skullBlock(), 3);
		level.setBlock(origin.offset(-4, 5, -5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(4, 5, -5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(-4, 4, 5), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(0, 2, -4), RuinType.CHAPEL, rand, false);
		scatterRubbleAndPath(level, origin, 7, 6, rand);
	}

	// ---------------------------------------------------------
	// 3. FORGOTTEN WATCHPOST BUNKER
	// ---------------------------------------------------------
	private static void buildBunker(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -4, 4, -4, 4, rand);
		BlockState chain = chainBlock();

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
		level.setBlock(origin.offset(-2, -1, 2), chain, 3);
		level.setBlock(origin.offset(2, -3, -2), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, -2, -2), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-3, -1, -3), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(3, 2, -3), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(2, -3, 2), RuinType.BUNKER, rand, false);
		scatterRubbleAndPath(level, origin, 5, 4, rand);
	}

	// ---------------------------------------------------------
	// 4. BROOKHAVEN ABANDONED SANATORIUM
	// ---------------------------------------------------------
	private static void buildSanatorium(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -8, 8, -7, 7, rand);
		BlockState stainBlock = crimsonCarpetBlock();
		BlockState cotBlock = weatheredCotBlock();
		BlockState chain = chainBlock();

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
		SanctuaryManager.placeGeneratorAt(level, origin.offset(6, 1, 5));
		level.setBlock(origin.offset(6, 1, 1), CampaignManager.lockedVaultBlockState(), 3);

		level.setBlock(origin.offset(-6, 1, -5), Blocks.BOOKSHELF.defaultBlockState(), 3);
		level.setBlock(origin.offset(-5, 1, -5), Blocks.BOOKSHELF.defaultBlockState(), 3);
		level.setBlock(origin.offset(-6, 2, -5), Blocks.BOOKSHELF.defaultBlockState(), 3);
		level.setBlock(origin.offset(-5, 2, -5), skullBlock(), 3);
		level.setBlock(origin.offset(6, 1, -5), Blocks.CAULDRON.defaultBlockState(), 3);
		level.setBlock(origin.offset(6, 1, 3), cotBlock, 3);
		level.setBlock(origin.offset(5, 1, 3), cotBlock, 3);
		level.setBlock(origin.offset(-6, 1, 2), cotBlock, 3);

		level.setBlock(origin.offset(0, 5, -5), chain, 3);
		level.setBlock(origin.offset(0, 4, -5), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 5, 2), chain, 3);
		level.setBlock(origin.offset(0, 4, 2), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-7, 4, -6), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(7, 4, -6), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(1, 4, -5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(-1, 4, 4), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(-6, 1, -3), RuinType.SANATORIUM, rand, false);
		placeLootChest(level, origin.offset(6, 1, -3), RuinType.SANATORIUM, rand, true);
		scatterRubbleAndPath(level, origin, 9, 7, rand);
	}

	// ---------------------------------------------------------
	// 5. BRENNENBURG DECAYED MANOR
	// ---------------------------------------------------------
	private static void buildManor(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -7, 7, -6, 6, rand);
		BlockState carpet = crimsonCarpetBlock();
		BlockState chain = chainBlock();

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

		level.setBlock(origin.offset(0, 9, 1), chain, 3);
		level.setBlock(origin.offset(0, 8, 1), chain, 3);
		level.setBlock(origin.offset(0, 7, 1), Blocks.IRON_BARS.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 6, 1), Blocks.LANTERN.defaultBlockState(), 3);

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
		level.setBlock(origin.offset(-3, -3, -4), skullBlock(), 3);

		for (int dy = -3; dy <= -1; dy++) {
			level.setBlock(origin.offset(0, dy, -2), Blocks.IRON_BARS.defaultBlockState(), 3);
			level.setBlock(origin.offset(-1, dy, -2), Blocks.IRON_BARS.defaultBlockState(), 3);
		}
		level.setBlock(origin.offset(-6, 8, -5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(6, 8, 5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(-5, -1, -4), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(-4, -3, -4), RuinType.MANOR, rand, false);
		placeLootChest(level, origin.offset(4, 6, -4), RuinType.MANOR, rand, true);
		scatterRubbleAndPath(level, origin, 8, 6, rand);
	}

	// ---------------------------------------------------------
	// 6. ASHEN FOG CEMETERY & UNDERGROUND CRYPT
	// ---------------------------------------------------------
	private static void buildCemetery(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -7, 7, -7, 7, rand);
		BlockState chain = chainBlock();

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
		level.setBlock(origin.offset(-4, 3, -5), chain, 3);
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
		level.setBlock(origin.offset(-2, -4, -3), skullBlock(), 3);
		level.setBlock(origin.offset(-2, -2, -2), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(2, -4, -3), RuinType.CEMETERY, rand, false);
		scatterRubbleAndPath(level, origin, 8, 7, rand);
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
		scatterRubbleAndPath(level, origin, 5, 4, rand);
	}

	// ---------------------------------------------------------
	// 8. SUNKEN TOLUCA FOG DOCK & BOATHOUSE (Silent Hill Lake Pier)
	// ---------------------------------------------------------
	private static void buildDock(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -4, 4, -4, 2, rand);
		BlockState chain = chainBlock();

		// Boathouse shack (x=-4..4, z=-4..2)
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 2; dz++) {
				level.setBlock(origin.offset(dx, 0, dz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
				for (int dy = 1; dy <= 6; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}
		for (int dy = 1; dy <= 4; dy++) {
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 2; dz++) {
					boolean wall = (Math.abs(dx) == 4 || dz == -4 || dz == 2);
					if (!wall) continue;
					if ((dz == 2 || dz == -4) && Math.abs(dx) <= 1 && dy <= 3) continue; // Open ends to pier
					if (dy == 2 && Math.abs(dx) == 4 && dz == -1) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
						continue;
					}
					BlockState m = (Math.abs(dx) == 4 && (dz == -4 || dz == 2))
						? Blocks.SPRUCE_LOG.defaultBlockState()
						: Blocks.DARK_OAK_PLANKS.defaultBlockState();
					level.setBlock(origin.offset(dx, dy, dz), m, 3);
				}
			}
		}
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 2; dz++) {
				if (rand.nextFloat() < 0.16f && Math.abs(dx) < 3) continue;
				level.setBlock(origin.offset(dx, 5, dz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
			}
		}

		// Long rotting wooden pier extending 11 blocks out into the mist (-Z)
		for (int dz = 3; dz <= 12; dz++) {
			for (int dx = -2; dx <= 2; dx++) {
				if (dz > 9 && Math.abs(dx) == 2 && rand.nextFloat() < 0.45f) continue; // Missing rotten planks
				level.setBlock(origin.offset(dx, 0, dz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
				for (int dy = 1; dy <= 5; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
			// Vertical submerged dock pilings every 3 blocks
			if (dz % 3 == 0) {
				for (int dy = -6; dy <= 2; dy++) {
					level.setBlock(origin.offset(-2, dy, dz), Blocks.SPRUCE_LOG.defaultBlockState(), 3);
					level.setBlock(origin.offset(2, dy, dz), Blocks.SPRUCE_LOG.defaultBlockState(), 3);
				}
			}
		}

		// Lonely Toluca Lake beacon lamp at pier tip + boathouse details
		level.setBlock(origin.offset(2, 3, 12), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 4, 12), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, 2, 6), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 4, -1), chain, 3);
		level.setBlock(origin.offset(0, 3, -1), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-3, 4, -3), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(3, 4, 1), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(-3, 1, -2), RuinType.DOCK, rand, false);
	}

	// ---------------------------------------------------------
	// 9. COLLAPSED MINE ENTRANCE & DEEP SHAFT (Amnesia / Silent Hill Mine)
	// ---------------------------------------------------------
	private static void buildMine(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -4, 4, -10, 4, rand);
		BlockState rail = railBlock();
		BlockState chain = chainBlock();

		// Outer stone cliff/portal mound + reinforced timber mine mouth (z = -10..2)
		for (int dz = -10; dz <= 2; dz++) {
			int tunnelY = (dz <= -2) ? Math.max(-5, (dz + 2)) : 0; // Slopes downward into the earth!
			for (int dx = -3; dx <= 3; dx++) {
				for (int dy = tunnelY - 1; dy <= tunnelY + 4; dy++) {
					boolean shell = (Math.abs(dx) == 3 || dy == tunnelY - 1 || dy == tunnelY + 4 || dz == -10);
					if (shell) {
						level.setBlock(origin.offset(dx, dy, dz), weatheredDeepslate(rand), 3);
					} else {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
					}
				}
			}
			// Timber support arches every 3 blocks
			if ((dz + 10) % 3 == 0) {
				for (int dy = tunnelY; dy <= tunnelY + 3; dy++) {
					level.setBlock(origin.offset(-2, dy, dz), Blocks.SPRUCE_LOG.defaultBlockState(), 3);
					level.setBlock(origin.offset(2, dy, dz), Blocks.SPRUCE_LOG.defaultBlockState(), 3);
				}
				for (int dx = -2; dx <= 2; dx++) {
					level.setBlock(origin.offset(dx, tunnelY + 3, dz), Blocks.SPRUCE_LOG.defaultBlockState(), 3);
				}
			}
			// Rusted minecart rails running straight into the dark shaft
			if (dz > -10) {
				level.setBlock(origin.offset(0, tunnelY, dz), rail, 3);
			}
		}

		// Hidden subterranean collapse chamber at end of shaft (z = -9..-7, y = -5..-2)
		level.setBlock(origin.offset(-1, -5, -8), Blocks.GRAVEL.defaultBlockState(), 3);
		level.setBlock(origin.offset(-1, -4, -8), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(1, -2, -8), chain, 3);
		level.setBlock(origin.offset(1, -3, -8), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, 2, 2), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 2, 2), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(-1, -5, -9), skullBlock(), 3);

		placeLootChest(level, origin.offset(1, -5, -9), RuinType.MINE, rand, false);
		scatterRubbleAndPath(level, origin, 6, 2, rand);
	}

	// ---------------------------------------------------------
	// 10. ABANDONED QUARANTINE CHECKPOINT (Silent Hill Roadblock)
	// ---------------------------------------------------------
	private static void buildCheckpoint(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -7, 7, -4, 4, rand);
		BlockState stain = crimsonCarpetBlock();

		// Cracked asphalt/gravel road surface
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				BlockState road = (Math.abs(dz) <= 2)
					? (rand.nextFloat() < 0.55f ? Blocks.GRAVEL.defaultBlockState() : weatheredDeepslate(rand))
					: Blocks.COARSE_DIRT.defaultBlockState();
				level.setBlock(origin.offset(dx, 0, dz), road, 3);
				for (int dy = 1; dy <= 7; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		// Perimeter rusted iron barricade fencing across the road
		for (int dx = -7; dx <= 7; dx++) {
			if (dx >= -1 && dx <= 1) continue; // Smashed gap in roadblock
			level.setBlock(origin.offset(dx, 1, 0), weatheredStone(rand), 3);
			level.setBlock(origin.offset(dx, 2, 0), Blocks.IRON_BARS.defaultBlockState(), 3);
			if (Math.abs(dx) == 7 || Math.abs(dx) == 3) {
				level.setBlock(origin.offset(dx, 3, 0), Blocks.IRON_BARS.defaultBlockState(), 3);
			}
		}

		// Guardhouse booth on West side (x = -7..-3, z = -4..-1)
		for (int dx = -7; dx <= -3; dx++) {
			for (int dz = -4; dz <= -1; dz++) {
				for (int dy = 1; dy <= 4; dy++) {
					boolean shell = (dx == -7 || dx == -3 || dz == -4 || dz == -1 || dy == 4);
					if (!shell) continue;
					if (dz == -1 && dx == -5 && dy <= 2) continue; // Doorway
					if (dx == -3 && (dz == -3 || dz == -2) && dy == 2) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.GLASS_PANE.defaultBlockState(), 3);
						continue;
					}
					level.setBlock(origin.offset(dx, dy, dz), (dy == 4) ? weatheredDeepslate(rand) : hospitalWall(rand), 3);
				}
			}
		}

		// Warning lamp posts, bloodstain in road gap & abandoned barricade sandbags
		level.setBlock(origin.offset(0, 0, 1), stain, 3);
		level.setBlock(origin.offset(2, 1, 1), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
		level.setBlock(origin.offset(3, 1, 1), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, 4, 0), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(3, 4, 0), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-6, 1, -3), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(-6, 2, -3), Blocks.LANTERN.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(-4, 1, -3), RuinType.CHECKPOINT, rand, false);
		scatterRubbleAndPath(level, origin, 8, 4, rand);
	}

	// ---------------------------------------------------------
	// 11. WITHERED MONOLITH RITUAL CLEARING (Folk Horror Stone Circle)
	// ---------------------------------------------------------
	private static void buildRitual(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -6, 6, -6, 6, rand);
		BlockState chain = chainBlock();

		// Ashen circular clearing
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				if (dx * dx + dz * dz > 38) continue;
				BlockState ground = (dx * dx + dz * dz <= 5)
					? Blocks.SOUL_SAND.defaultBlockState()
					: (rand.nextFloat() < 0.50f ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
				level.setBlock(origin.offset(dx, 0, dz), ground, 3);
				for (int dy = 1; dy <= 7; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		// 6 jagged mossy monolith pillars arranged in an ominous ring
		int[][] monoliths = {{0, -5}, {4, -3}, {4, 3}, {0, 5}, {-4, 3}, {-4, -3}};
		for (int i = 0; i < monoliths.length; i++) {
			int mx = monoliths[i][0];
			int mz = monoliths[i][1];
			int h = 4 + (i % 3);
			for (int dy = 1; dy <= h; dy++) {
				level.setBlock(origin.offset(mx, dy, mz), weatheredDeepslate(rand), 3);
			}
			if (i % 2 == 0) {
				level.setBlock(origin.offset(mx, h + 1, mz), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
			} else {
				level.setBlock(origin.offset(mx, h, mz + (mz > 0 ? -1 : 1)), chain, 3);
			}
		}

		// Central sacrificial deepslate altar + skulls + buried offering chest
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				level.setBlock(origin.offset(dx, 1, dz), weatheredDeepslate(rand), 3);
			}
		}
		level.setBlock(origin.offset(0, 2, 0), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-1, 2, 0), skullBlock(), 3);
		level.setBlock(origin.offset(1, 2, 0), skullBlock(), 3);
		level.setBlock(origin.offset(0, 2, -1), Blocks.COBWEB.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(0, 2, 1), RuinType.RITUAL, rand, false);
	}


	// ---------------------------------------------------------
	// 12. SILENT HOLLOW ABANDONED GHOST TOWN (31x31 Multi-Building Megastructure!)
	// ---------------------------------------------------------
	private static void buildGhostTown(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -15, 15, -15, 15, rand);
		BlockState stain = crimsonCarpetBlock();
		BlockState chain = chainBlock();
		BlockState wallTrim = stoneWallBlock();

		// Clear & lay cracked crossroads asphalt/gravel & dead earth
		for (int dx = -15; dx <= 15; dx++) {
			for (int dz = -15; dz <= 15; dz++) {
				boolean isRoad = (Math.abs(dx) <= 2 || Math.abs(dz) <= 2);
				BlockState ground = isRoad
					? (rand.nextFloat() < 0.62f ? Blocks.GRAVEL.defaultBlockState() : weatheredDeepslate(rand))
					: (rand.nextFloat() < 0.50f ? Blocks.COARSE_DIRT.defaultBlockState() : weatheredStone(rand));
				level.setBlock(origin.offset(dx, 0, dz), ground, 3);
				for (int dy = 1; dy <= 11; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		// 4 Fog Streetlamps around central crossroads
		int[][] lamps = {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}};
		for (int i = 0; i < lamps.length; i++) {
			int lx = lamps[i][0];
			int lz = lamps[i][1];
			level.setBlock(origin.offset(lx, 1, lz), weatheredDeepslate(rand), 3);
			level.setBlock(origin.offset(lx, 2, lz), wallTrim, 3);
			level.setBlock(origin.offset(lx, 3, lz), Blocks.IRON_BARS.defaultBlockState(), 3);
			level.setBlock(origin.offset(lx, 4, lz), Blocks.IRON_BARS.defaultBlockState(), 3);
			level.setBlock(origin.offset(lx, 5, lz), weatheredDeepslate(rand), 3);
			if (i % 2 == 0) {
				level.setBlock(origin.offset(lx, 6, lz), Blocks.LANTERN.defaultBlockState(), 3);
			} else {
				level.setBlock(origin.offset(lx, 6, lz), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
			}
		}
		level.setBlock(origin.offset(0, 0, 0), stain, 3);
		level.setBlock(origin.offset(1, 0, 1), stain, 3);

		// BUILDING A (NW Quadrant): Town Watch Office w/ Sanctuary Generator (x=-13..-5, z=-13..-5)
		buildTownHouse(level, origin, -13, -5, -13, -5, 6, false, rand);
		SanctuaryManager.placeGeneratorAt(level, origin.offset(-11, 1, -11));
		level.setBlock(origin.offset(-7, 1, -9), CampaignManager.lockedVaultBlockState(), 3);
		level.setBlock(origin.offset(-9, 1, -12), Blocks.BOOKSHELF.defaultBlockState(), 3);
		level.setBlock(origin.offset(-8, 1, -12), Blocks.BOOKSHELF.defaultBlockState(), 3);
		placeLootChest(level, origin.offset(-7, 1, -11), RuinType.GHOSTTOWN, rand, false);

		// BUILDING B (NE Quadrant): Abandoned General Store (x=5..13, z=-13..-5)
		buildTownHouse(level, origin, 5, 13, -13, -5, 5, true, rand);
		for (int dx = 7; dx <= 11; dx++) {
			level.setBlock(origin.offset(dx, 1, -10), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		}
		level.setBlock(origin.offset(9, 2, -10), Blocks.LANTERN.defaultBlockState(), 3);
		placeLootChest(level, origin.offset(11, 1, -11), RuinType.GHOSTTOWN, rand, true);

		// BUILDING C (SW Quadrant): Collapsed Town Clinic (x=-13..-5, z=5..13)
		buildTownHouse(level, origin, -13, -5, 5, 13, 5, false, rand);
		level.setBlock(origin.offset(-9, 0, 9), stain, 3);
		level.setBlock(origin.offset(-11, 1, 11), Blocks.CAULDRON.defaultBlockState(), 3);
		level.setBlock(origin.offset(-7, 1, 11), weatheredCotBlock(), 3);
		level.setBlock(origin.offset(-9, 4, 9), chain, 3);
		level.setBlock(origin.offset(-9, 3, 9), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		placeLootChest(level, origin.offset(-11, 1, 7), RuinType.GHOSTTOWN, rand, true);

		// SE Quadrant: Ruined Town Memorial Yard & Dead Tree (x=6..12, z=6..12)
		for (int dx = 6; dx <= 12; dx++) {
			for (int dz = 6; dz <= 12; dz++) {
				if (dx == 6 || dx == 12 || dz == 6 || dz == 12) {
					if (dx == 6 && dz == 9) continue;
					level.setBlock(origin.offset(dx, 1, dz), weatheredDeepslate(rand), 3);
					level.setBlock(origin.offset(dx, 2, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
				}
			}
		}
		for (int dy = 1; dy <= 5; dy++) {
			level.setBlock(origin.offset(9, dy, 9), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
		}
		level.setBlock(origin.offset(10, 4, 9), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
		level.setBlock(origin.offset(10, 3, 9), chain, 3);
		level.setBlock(origin.offset(8, 1, 10), skullBlock(), 3);
	}

	private static void buildTownHouse(ServerLevel level, BlockPos origin, int minX, int maxX, int minZ, int maxZ, int h, boolean woodStyle, Random rand) {
		for (int dx = minX; dx <= maxX; dx++) {
			for (int dz = minZ; dz <= maxZ; dz++) {
				level.setBlock(origin.offset(dx, 0, dz), woodStyle ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState(), 3);
				for (int dy = 1; dy <= h; dy++) {
					boolean wall = (dx == minX || dx == maxX || dz == minZ || dz == maxZ);
					if (!wall) continue;
					int midX = (minX + maxX) / 2;
					int midZ = (minZ + maxZ) / 2;
					// Door facing the crossroads center
					boolean door = ((minZ < 0 && dz == maxZ) || (minZ > 0 && dz == minZ)) && Math.abs(dx - midX) <= 1 && dy <= 3;
					if (door) continue;
					boolean win = (dy == 2 || dy == 3) && ((Math.abs(dx - midX) == 2 && (dz == minZ || dz == maxZ)) || (dz == midZ && (dx == minX || dx == maxX)));
					if (win) {
						level.setBlock(origin.offset(dx, dy, dz), rand.nextFloat() < 0.45f ? Blocks.IRON_BARS.defaultBlockState() : Blocks.GLASS_PANE.defaultBlockState(), 3);
						continue;
					}
					if (dy == h && rand.nextFloat() < 0.25f) continue;
					boolean corner = (dx == minX || dx == maxX) && (dz == minZ || dz == maxZ);
					BlockState m = corner ? Blocks.DARK_OAK_LOG.defaultBlockState()
						: (woodStyle ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : hospitalWall(rand));
					level.setBlock(origin.offset(dx, dy, dz), m, 3);
				}
				if (rand.nextFloat() > 0.18f) {
					level.setBlock(origin.offset(dx, h + 1, dz), weatheredDeepslate(rand), 3);
				}
			}
		}
		level.setBlock(origin.offset(minX + 1, h - 1, minZ + 1), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(maxX - 1, h - 1, maxZ - 1), Blocks.COBWEB.defaultBlockState(), 3);
	}

	// ---------------------------------------------------------
	// 13. BRENNENBURG UNDERGROUND CATACOMBS (Deep Multi-Chamber Dungeon!)
	// ---------------------------------------------------------
	private static void buildCatacombs(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -4, 4, -4, 4, rand);
		BlockState chain = chainBlock();

		// Surface Gothic Entrance Mausoleum (x=-3..3, z=-3..3, y=0..5)
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				level.setBlock(origin.offset(dx, 0, dz), weatheredDeepslate(rand), 3);
				for (int dy = 1; dy <= 6; dy++) {
					boolean shell = (Math.abs(dx) == 3 || Math.abs(dz) == 3 || dy == 5);
					if (dz == 3 && Math.abs(dx) <= 1 && dy <= 3) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
					} else if (shell && dy <= 5) {
						level.setBlock(origin.offset(dx, dy, dz), weatheredDeepslate(rand), 3);
					} else {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
					}
				}
			}
		}
		level.setBlock(origin.offset(-2, 3, 3), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 3, 3), Blocks.SOUL_LANTERN.defaultBlockState(), 3);

		// Deep Underground Catacombs Complex (x=-10..10, z=-14..4, y=-11..-5)
		for (int dx = -10; dx <= 10; dx++) {
			for (int dz = -14; dz <= 4; dz++) {
				for (int dy = -11; dy <= -5; dy++) {
					boolean outer = (Math.abs(dx) == 10 || dz == -14 || dz == 4 || dy == -11 || dy == -5);
					boolean inMainHall = (Math.abs(dx) <= 3 && dz >= -13 && dz <= 3);
					boolean inCrossWing = (Math.abs(dx) <= 9 && dz >= -9 && dz <= -5);
					if (outer || (!inMainHall && !inCrossWing)) {
						level.setBlock(origin.offset(dx, dy, dz), weatheredDeepslate(rand), 3);
					} else {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
					}
				}
			}
		}

		// Descending Spiral/Straight Stone Staircase Shaft (y=0 down to y=-10)
		for (int step = 0; step <= 10; step++) {
			int sz = 1 - (step / 2);
			int sx = (step % 2 == 0) ? 0 : 1;
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = 1; dy <= 3; dy++) {
					level.setBlock(origin.offset(dx, -step + dy, sz), Blocks.AIR.defaultBlockState(), 3);
				}
				level.setBlock(origin.offset(dx, -step, sz), weatheredStone(rand), 3);
			}
			if (sx == 1) {
				level.setBlock(origin.offset(0, -step, sz), Blocks.STONE_BRICK_SLAB.defaultBlockState(), 3);
			}
		}
		// Clear entry hatch
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -2; dz <= 1; dz++) {
				level.setBlock(origin.offset(dx, 0, dz), Blocks.AIR.defaultBlockState(), 3);
			}
		}

		// Burial Alcove Iron Bars, Skulls, Hanging Chains & Soul Lanterns
		for (int dz = -12; dz <= -4; dz += 4) {
			level.setBlock(origin.offset(-3, -6, dz), chain, 3);
			level.setBlock(origin.offset(-3, -7, dz), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
			level.setBlock(origin.offset(3, -6, dz), chain, 3);
			level.setBlock(origin.offset(3, -7, dz), Blocks.LANTERN.defaultBlockState(), 3);
		}
		for (int dy = -10; dy <= -7; dy++) {
			level.setBlock(origin.offset(-6, dy, -9), Blocks.IRON_BARS.defaultBlockState(), 3);
			level.setBlock(origin.offset(6, dy, -9), Blocks.IRON_BARS.defaultBlockState(), 3);
		}
		level.setBlock(origin.offset(-8, -10, -7), skullBlock(), 3);
		level.setBlock(origin.offset(8, -10, -7), skullBlock(), 3);
		level.setBlock(origin.offset(0, -10, -12), Blocks.SOUL_SAND.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, -7, -12), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, -7, -12), Blocks.COBWEB.defaultBlockState(), 3);

		// Underground Sanctuary Generator & 3 Deep Dungeon Chests
		SanctuaryManager.placeGeneratorAt(level, origin.offset(-8, -10, -6));
		level.setBlock(origin.offset(0, -10, -11), CampaignManager.lockedVaultBlockState(), 3);
		placeLootChest(level, origin.offset(0, -10, -13), RuinType.CATACOMBS, rand, false);
		placeLootChest(level, origin.offset(8, -10, -6), RuinType.CATACOMBS, rand, true);
		placeLootChest(level, origin.offset(-8, -10, -8), RuinType.CATACOMBS, rand, true);
		scatterRubbleAndPath(level, origin, 5, 3, rand);
	}

	// ---------------------------------------------------------
	// 14. RUINED GOTHIC CLOCKTOWER (24-Block-Tall Spire Piercing the Mist!)
	// ---------------------------------------------------------
	private static void buildClocktower(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -5, 5, -5, 5, rand);
		BlockState chain = chainBlock();
		BlockState wallTrim = stoneWallBlock();

		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				level.setBlock(origin.offset(dx, 0, dz), weatheredDeepslate(rand), 3);
				for (int dy = 1; dy <= 25; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		// Tall 22-block gothic stone tower
		for (int dy = 1; dy <= 22; dy++) {
			int r = (dy <= 15) ? 4 : 3;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					boolean isWall = (Math.abs(dx) == r || Math.abs(dz) == r);
					if (!isWall) continue;
					if (dz == 4 && Math.abs(dx) <= 1 && dy <= 4) continue; // Grand entrance

					// Tall belfry arches near top (y=17..20) & clockface windows (y=11..13)
					boolean belfryArch = (dy >= 17 && dy <= 20) && ((dx == 0 && Math.abs(dz) == r) || (dz == 0 && Math.abs(dx) == r));
					boolean clockFace = (dy >= 11 && dy <= 13) && ((Math.abs(dx) <= 1 && Math.abs(dz) == r) || (Math.abs(dz) <= 1 && Math.abs(dx) == r));
					if (belfryArch) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
						continue;
					}
					if (clockFace) {
						level.setBlock(origin.offset(dx, dy, dz), (dy == 12 && (dx == 0 || dz == 0)) ? Blocks.SOUL_LANTERN.defaultBlockState() : Blocks.GLASS_PANE.defaultBlockState(), 3);
						continue;
					}

					boolean corner = (Math.abs(dx) == r && Math.abs(dz) == r);
					BlockState mat = corner ? weatheredDeepslate(rand) : weatheredStone(rand);
					level.setBlock(origin.offset(dx, dy, dz), mat, 3);
				}
			}
		}

		// Jagged crenellated gothic spire top
		for (int dx = -3; dx <= 3; dx += 2) {
			level.setBlock(origin.offset(dx, 23, -3), wallTrim, 3);
			level.setBlock(origin.offset(dx, 23, 3), wallTrim, 3);
			level.setBlock(origin.offset(-3, 23, dx), wallTrim, 3);
			level.setBlock(origin.offset(3, 23, dx), wallTrim, 3);
		}

		// 3 Interior timber floors + central spiral stair & giant hanging bell mechanism!
		int[] floors = {6, 12, 16};
		for (int fy : floors) {
			int r = (fy >= 16) ? 2 : 3;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue; // Central chain & stair shaft
					level.setBlock(origin.offset(dx, fy, dz), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
				}
			}
		}
		int[][] spiral = {{1, 0}, {1, -1}, {0, -1}, {-1, -1}, {-1, 0}, {-1, 1}, {0, 1}, {1, 1}};
		for (int dy = 1; dy <= 16; dy++) {
			int[] s = spiral[(dy - 1) % spiral.length];
			level.setBlock(origin.offset(s[0], dy, s[1]), Blocks.STONE_BRICK_SLAB.defaultBlockState(), 3);
		}
		// Giant iron chain descending through the entire clocktower center + belfry lanterns
		for (int dy = 4; dy <= 21; dy++) {
			level.setBlock(origin.offset(0, dy, 0), chain, 3);
		}
		level.setBlock(origin.offset(0, 22, 0), weatheredDeepslate(rand), 3);
		level.setBlock(origin.offset(0, 19, 0), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 18, 0), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, 1, -2), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 17, 2), Blocks.COBWEB.defaultBlockState(), 3);

		SanctuaryManager.placeGeneratorAt(level, origin.offset(-3, 1, -3));
		level.setBlock(origin.offset(-2, 17, 2), CampaignManager.lockedVaultBlockState(), 3);
		placeLootChest(level, origin.offset(2, 17, -2), RuinType.CLOCKTOWER, rand, false);
		placeLootChest(level, origin.offset(3, 1, -3), RuinType.CLOCKTOWER, rand, true);
		scatterRubbleAndPath(level, origin, 6, 4, rand);
	}

	// ---------------------------------------------------------
	// 15. CRASHED EVACUATION CONVOY (Highway Ambush Wreckage!)
	// ---------------------------------------------------------
	private static void buildConvoy(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -12, 12, -6, 6, rand);
		BlockState stain = crimsonCarpetBlock();

		// Cracked highway tarmac
		for (int dx = -12; dx <= 12; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				BlockState g = (Math.abs(dz) <= 3)
					? (rand.nextFloat() < 0.55f ? Blocks.GRAVEL.defaultBlockState() : weatheredDeepslate(rand))
					: Blocks.COARSE_DIRT.defaultBlockState();
				level.setBlock(origin.offset(dx, 0, dz), g, 3);
				for (int dy = 1; dy <= 6; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		// Wrecked Evacuation Truck #1 (West side, x=-10..-3, z=-2..1)
		buildWreckedTruck(level, origin, -10, -2, rand);
		// Wrecked Evacuation Truck #2 (East side, angled offset x=2..9, z=0..3)
		buildWreckedTruck(level, origin, 2, 0, rand);

		// Smoking engine fire, blood trail & roadblock debris
		level.setBlock(origin.offset(-2, 1, -1), Blocks.CAMPFIRE.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 0, 1), stain, 3);
		level.setBlock(origin.offset(-1, 0, 0), stain, 3);
		level.setBlock(origin.offset(1, 1, -2), Blocks.IRON_BARS.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 1, -2), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
		level.setBlock(origin.offset(-1, 1, -2), Blocks.IRON_BARS.defaultBlockState(), 3);
		level.setBlock(origin.offset(1, 2, -2), Blocks.LANTERN.defaultBlockState(), 3);

		placeLootChest(level, origin.offset(-8, 2, -1), RuinType.CONVOY, rand, false);
		placeLootChest(level, origin.offset(4, 2, 1), RuinType.CONVOY, rand, true);
	}

	private static void buildWreckedTruck(ServerLevel level, BlockPos origin, int startX, int startZ, Random rand) {
		// 4 heavy tires (deepslate/obsidian feel)
		int[] wx = {startX + 1, startX + 6};
		int[] wz = {startZ, startZ + 3};
		for (int x : wx) {
			for (int z : wz) {
				level.setBlock(origin.offset(x, 1, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
			}
		}
		// Chassis deck (y=1..2) + armored cargo bay (x=startX..startX+4) + cab (x=startX+5..startX+7)
		for (int dx = 0; dx <= 7; dx++) {
			for (int dz = 0; dz <= 3; dz++) {
				level.setBlock(origin.offset(startX + dx, 1, startZ + dz), weatheredDeepslate(rand), 3);
				boolean wall = (dx == 0 || dx == 5 || dx == 7 || dz == 0 || dz == 3);
				if (dx == 0 && (dz == 1 || dz == 2)) continue; // Open rear tailgate to loot!
				if (wall) {
					BlockState m = (dx >= 5 && (dz == 0 || dz == 3 || dx == 7)) ? Blocks.GLASS_PANE.defaultBlockState() : weatheredStone(rand);
					level.setBlock(origin.offset(startX + dx, 2, startZ + dz), m, 3);
					if (dx <= 5 && rand.nextFloat() > 0.15f) {
						level.setBlock(origin.offset(startX + dx, 3, startZ + dz), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
					}
				}
				if (dx <= 6 && rand.nextFloat() > 0.22f) {
					level.setBlock(origin.offset(startX + dx, 4, startZ + dz), weatheredDeepslate(rand), 3);
				}
			}
		}
		level.setBlock(origin.offset(startX + 7, 2, startZ + 1), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(startX + 2, 3, startZ + 1), Blocks.COBWEB.defaultBlockState(), 3);
	}


	// ---------------------------------------------------------
	// 16. SIGNAL HILL TRANSMISSION TOWER (32-Block Finale Megastructure!)
	// ---------------------------------------------------------
	private static void buildTransmissionTower(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -6, 6, -6, 6, rand);
		BlockState chain = chainBlock();

		// Concrete/deepslate control compound base (x=-5..5, z=-5..5)
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				level.setBlock(origin.offset(dx, 0, dz), weatheredDeepslate(rand), 3);
				for (int dy = 1; dy <= 34; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		// Armored Radio Control Bunker at ground level (y=1..5)
		for (int dy = 1; dy <= 5; dy++) {
			for (int dx = -5; dx <= 5; dx++) {
				for (int dz = -5; dz <= 5; dz++) {
					boolean shell = (Math.abs(dx) == 5 || Math.abs(dz) == 5 || dy == 5);
					if (!shell) continue;
					if (dz == 5 && Math.abs(dx) <= 1 && dy <= 3) continue; // Blast doorway
					if (dy == 2 && (Math.abs(dx) == 5 && Math.abs(dz) <= 1)) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
						continue;
					}
					level.setBlock(origin.offset(dx, dy, dz), (dy <= 2 || dy == 5) ? weatheredDeepslate(rand) : hospitalWall(rand), 3);
				}
			}
		}

		// Towering 28-block Steel Lattice Radio Mast rising above the bunker (y=6..33)!
		for (int dy = 6; dy <= 28; dy++) {
			int r = (dy <= 14) ? 3 : (dy <= 22 ? 2 : 1);
			// 4 corner lattice legs
			level.setBlock(origin.offset(-r, dy, -r), Blocks.IRON_BARS.defaultBlockState(), 3);
			level.setBlock(origin.offset(r, dy, -r), Blocks.IRON_BARS.defaultBlockState(), 3);
			level.setBlock(origin.offset(-r, dy, r), Blocks.IRON_BARS.defaultBlockState(), 3);
			level.setBlock(origin.offset(r, dy, r), Blocks.IRON_BARS.defaultBlockState(), 3);
			// Horizontal cross-bracing every 4 blocks
			if (dy % 4 == 0) {
				for (int k = -r; k <= r; k++) {
					level.setBlock(origin.offset(k, dy, -r), weatheredDeepslate(rand), 3);
					level.setBlock(origin.offset(k, dy, r), weatheredDeepslate(rand), 3);
					level.setBlock(origin.offset(-r, dy, k), weatheredDeepslate(rand), 3);
					level.setBlock(origin.offset(r, dy, k), weatheredDeepslate(rand), 3);
				}
			}
		}
		// Central antenna needle & glowing crimson/spectral warning beacons at the summit!
		for (int dy = 26; dy <= 32; dy++) {
			level.setBlock(origin.offset(0, dy, 0), chain, 3);
		}
		level.setBlock(origin.offset(0, 33, 0), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, 21, -2), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 21, 2), Blocks.LANTERN.defaultBlockState(), 3);

		// Inside Control Bunker: CENTRAL RELAY CONSOLE (Lodestone) + Sanctuary Generator + Supplies!
		level.setBlock(origin.offset(0, 1, 0), CampaignManager.towerConsoleBlockState(), 3);
		level.setBlock(origin.offset(-1, 1, 0), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(1, 1, 0), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(-1, 2, 0), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(1, 2, 0), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 4, 0), chain, 3);

		SanctuaryManager.placeGeneratorAt(level, origin.offset(-3, 1, -3));
		placeLootChest(level, origin.offset(3, 1, -3), RuinType.TOWER, rand, false);
		scatterRubbleAndPath(level, origin, 7, 5, rand);
	}


	// ---------------------------------------------------------
	// 17. WISH HOUSE BURNED ORPHANAGE (Two-Story Charred Silent Hill Dormitory!)
	// ---------------------------------------------------------
	private static void buildOrphanage(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -8, 8, -7, 7, rand);
		BlockState cot = weatheredCotBlock();
		BlockState chain = chainBlock();

		for (int dx = -8; dx <= 8; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				BlockState fl = (rand.nextFloat() < 0.30f) ? Blocks.GRAVEL.defaultBlockState() : Blocks.DARK_OAK_PLANKS.defaultBlockState();
				level.setBlock(origin.offset(dx, 0, dz), fl, 3);
				for (int dy = 1; dy <= 11; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		// Charred stone & scorched timber two-story exterior (y=1..9)
		for (int dy = 1; dy <= 9; dy++) {
			for (int dx = -8; dx <= 8; dx++) {
				for (int dz = -7; dz <= 7; dz++) {
					boolean outer = (Math.abs(dx) == 8 || Math.abs(dz) == 7);
					if (!outer) continue;
					if (dz == 7 && Math.abs(dx) <= 1 && dy <= 3) continue; // Front doors
					boolean win = ((dy == 2 || dy == 3 || dy == 6 || dy == 7)
						&& ((Math.abs(dx) == 8 && (dz == -4 || dz == 0 || dz == 4))
						|| (Math.abs(dz) == 7 && (dx == -5 || dx == 5))));
					if (win) {
						level.setBlock(origin.offset(dx, dy, dz), rand.nextFloat() < 0.55f ? Blocks.IRON_BARS.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
						continue;
					}
					if (dy >= 7 && rand.nextFloat() < 0.25f) continue; // Fire-collapsed upper wall gaps!
					BlockState m = (dy <= 4 || Math.abs(dx) == 8 && Math.abs(dz) == 7)
						? weatheredDeepslate(rand)
						: (rand.nextFloat() < 0.45f ? Blocks.DARK_OAK_LOG.defaultBlockState() : weatheredStone(rand));
					level.setBlock(origin.offset(dx, dy, dz), m, 3);
				}
			}
		}

		// Scorched 2nd-floor dormitory deck (y=5) with burned-out holes
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				if (Math.abs(dx) <= 1 && dz >= 1 && dz <= 4) continue; // Stairwell opening
				if (rand.nextFloat() < 0.14f) continue;
				level.setBlock(origin.offset(dx, 5, dz), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
			}
		}

		// Collapsed charred roof rafters (y=10)
		for (int dz = -6; dz <= 6; dz += 3) {
			for (int dx = -8; dx <= 8; dx++) {
				if (rand.nextFloat() < 0.22f) continue;
				level.setBlock(origin.offset(dx, 10, dz), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
			}
		}

		// Stairs up to burnt dormitory
		for (int s = 1; s <= 4; s++) {
			level.setBlock(origin.offset(-1, s, 5 - s), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
			level.setBlock(origin.offset(0, s, 5 - s), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		}

		// Rows of eerie abandoned child cots upstairs & burnt hearth downstairs
		for (int dz = -4; dz <= 2; dz += 3) {
			level.setBlock(origin.offset(-6, 6, dz), cot, 3);
			level.setBlock(origin.offset(-5, 6, dz), cot, 3);
			level.setBlock(origin.offset(6, 6, dz), cot, 3);
			level.setBlock(origin.offset(5, 6, dz), cot, 3);
		}
		level.setBlock(origin.offset(0, 1, -6), Blocks.CAMPFIRE.defaultBlockState(), 3);
		level.setBlock(origin.offset(-3, 1, -5), Blocks.BOOKSHELF.defaultBlockState(), 3);
		level.setBlock(origin.offset(3, 1, -5), Blocks.BOOKSHELF.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 4, 0), chain, 3);
		level.setBlock(origin.offset(0, 3, 0), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-6, 9, -5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(6, 9, 5), Blocks.COBWEB.defaultBlockState(), 3);

		// Locked Iron Vault behind fireplace + Sanctuary Generator + 2 Chests
		level.setBlock(origin.offset(0, 1, -5), CampaignManager.lockedVaultBlockState(), 3);
		SanctuaryManager.placeGeneratorAt(level, origin.offset(-6, 1, 5));
		placeLootChest(level, origin.offset(6, 1, -5), RuinType.ORPHANAGE, rand, false);
		placeLootChest(level, origin.offset(-6, 6, -5), RuinType.ORPHANAGE, rand, true);
		scatterRubbleAndPath(level, origin, 9, 7, rand);
	}

	// ---------------------------------------------------------
	// 18. TOLUCA ABANDONED TRAIN STATION & 2 EXPLORABLE RAILCARS!
	// ---------------------------------------------------------
	private static void buildTrainStation(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -13, 13, -6, 6, rand);
		BlockState rail = railBlock();
		BlockState chain = chainBlock();

		for (int dx = -13; dx <= 13; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				BlockState g = (dz >= -1 && dz <= 3)
					? Blocks.GRAVEL.defaultBlockState() // Ballast railbed
					: weatheredStone(rand); // Passenger platform
				level.setBlock(origin.offset(dx, 0, dz), g, 3);
				for (int dy = 1; dy <= 8; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
			// Rusty rail tracks running full length along z=1
			level.setBlock(origin.offset(dx, 1, 1), rail, 3);
		}

		// Raised Stone Passenger Platform on North side (z=-6..-2, y=1) + rusted metal canopy (y=6)
		for (int dx = -12; dx <= 12; dx++) {
			for (int dz = -6; dz <= -2; dz++) {
				level.setBlock(origin.offset(dx, 1, dz), (dz == -2) ? Blocks.POLISHED_ANDESITE.defaultBlockState() : weatheredStone(rand), 3);
			}
			for (int dz = -6; dz <= -1; dz++) {
				if (rand.nextFloat() > 0.14f) {
					level.setBlock(origin.offset(dx, 6, dz), weatheredDeepslate(rand), 3);
				}
			}
		}
		for (int px = -11; px <= 11; px += 5) {
			for (int dy = 2; dy <= 5; dy++) {
				level.setBlock(origin.offset(px, dy, -3), Blocks.IRON_BARS.defaultBlockState(), 3);
			}
			level.setBlock(origin.offset(px, 5, -2), (px == 0) ? Blocks.SOUL_LANTERN.defaultBlockState() : Blocks.LANTERN.defaultBlockState(), 3);
		}

		// Ticket Office Booth at West end of platform (x=-12..-7, z=-6..-3)
		for (int dx = -12; dx <= -7; dx++) {
			for (int dz = -6; dz <= -3; dz++) {
				for (int dy = 2; dy <= 5; dy++) {
					boolean shell = (dx == -12 || dx == -7 || dz == -6 || dz == -3);
					if (!shell) continue;
					if (dx == -7 && dz == -4 && dy <= 3) continue; // Door
					if (dz == -3 && (dx == -10 || dx == -9) && dy == 3) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
						continue;
					}
					level.setBlock(origin.offset(dx, dy, dz), hospitalWall(rand), 3);
				}
			}
		}

		// TWO EXPLORABLE ABANDONED RAILCARS on the tracks (z=-1..3)!
		buildTrainCar(level, origin, -11, -2, rand);
		buildTrainCar(level, origin, 2, 11, rand);
		// Iron coupler chain linking the two train cars
		level.setBlock(origin.offset(-1, 2, 1), chain, 3);
		level.setBlock(origin.offset(0, 2, 1), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(1, 2, 1), chain, 3);

		SanctuaryManager.placeGeneratorAt(level, origin.offset(-10, 2, -5));
		placeLootChest(level, origin.offset(8, 2, 1), RuinType.STATION, rand, false);
		placeLootChest(level, origin.offset(-8, 2, 1), RuinType.STATION, rand, true);
	}

	private static void buildTrainCar(ServerLevel level, BlockPos origin, int minX, int maxX, Random rand) {
		for (int dx = minX; dx <= maxX; dx++) {
			for (int dz = -1; dz <= 3; dz++) {
				level.setBlock(origin.offset(dx, 1, dz), weatheredDeepslate(rand), 3);
				for (int dy = 2; dy <= 5; dy++) {
					boolean shell = (dx == minX || dx == maxX || dz == -1 || dz == 3 || dy == 5);
					if (!shell) continue;
					int midX = (minX + maxX) / 2;
					// Wide sliding side doors facing platform (dz=-1) and end walkways
					if (dz == -1 && Math.abs(dx - midX) <= 1 && dy <= 3) continue;
					if ((dx == minX || dx == maxX) && dz == 1 && dy <= 3) continue;
					if ((dz == -1 || dz == 3) && dy == 3 && Math.abs(dx - midX) >= 2 && dx != minX && dx != maxX) {
						level.setBlock(origin.offset(dx, dy, dz), rand.nextFloat() < 0.45f ? Blocks.AIR.defaultBlockState() : Blocks.GLASS_PANE.defaultBlockState(), 3);
						continue;
					}
					level.setBlock(origin.offset(dx, dy, dz), (dy == 5) ? weatheredDeepslate(rand) : Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
				}
			}
		}
		level.setBlock(origin.offset((minX + maxX) / 2, 4, 1), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(minX + 1, 4, 2), Blocks.COBWEB.defaultBlockState(), 3);
	}

	// ---------------------------------------------------------
	// 19. SUBTERRANEAN PROJECT NOCTURNE RESEARCH LAB (Deep Clinical Bunker!)
	// ---------------------------------------------------------
	private static void buildResearchLab(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -4, 4, -4, 4, rand);
		BlockState stain = crimsonCarpetBlock();

		// Surface Concrete Elevator Airlock (x=-3..3, z=-3..3, y=0..4)
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				level.setBlock(origin.offset(dx, 0, dz), weatheredDeepslate(rand), 3);
				for (int dy = 1; dy <= 5; dy++) {
					boolean shell = (Math.abs(dx) == 3 || Math.abs(dz) == 3 || dy == 4);
					if (dz == 3 && Math.abs(dx) <= 1 && dy <= 2) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
					} else if (shell && dy <= 4) {
						level.setBlock(origin.offset(dx, dy, dz), weatheredDeepslate(rand), 3);
					} else {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
					}
				}
			}
		}
		level.setBlock(origin.offset(0, 3, 3), Blocks.SOUL_LANTERN.defaultBlockState(), 3);

		// Deep Clinical Underground Laboratory (x=-9..9, z=-13..4, y=-10..-4)
		for (int dx = -9; dx <= 9; dx++) {
			for (int dz = -13; dz <= 4; dz++) {
				for (int dy = -10; dy <= -4; dy++) {
					boolean shell = (Math.abs(dx) == 9 || dz == -13 || dz == 4 || dy == -10 || dy == -4);
					if (shell) {
						BlockState mat = (dy == -10) ? Blocks.POLISHED_ANDESITE.defaultBlockState()
							: (dy == -4 ? weatheredDeepslate(rand) : hospitalWall(rand));
						level.setBlock(origin.offset(dx, dy, dz), mat, 3);
					} else {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
					}
				}
			}
		}

		// Staircase descending from Airlock into Sub-Level B
		for (int s = 0; s <= 9; s++) {
			int sz = 1 - (s / 2);
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = 1; dy <= 3; dy++) {
					level.setBlock(origin.offset(dx, -s + dy, sz), Blocks.AIR.defaultBlockState(), 3);
				}
				level.setBlock(origin.offset(dx, -s, sz), Blocks.POLISHED_ANDESITE.defaultBlockState(), 3);
			}
		}
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -2; dz <= 1; dz++) {
				level.setBlock(origin.offset(dx, 0, dz), Blocks.AIR.defaultBlockState(), 3);
			}
		}

		// 4 Glass-and-Iron Specimen Containment Chambers along West & East laboratory wings!
		for (int dz = -11; dz <= -3; dz++) {
			for (int dy = -9; dy <= -5; dy++) {
				boolean doorway = (dz == -9 || dz == -5) && dy <= -7;
				boolean glassWall = (dz == -10 || dz == -8 || dz == -6 || dz == -4) && dy >= -8 && dy <= -6;
				if (!doorway) {
					BlockState w = glassWall ? Blocks.GLASS_PANE.defaultBlockState() : hospitalWall(rand);
					level.setBlock(origin.offset(-3, dy, dz), w, 3);
					level.setBlock(origin.offset(3, dy, dz), w, 3);
				}
			}
		}
		// Breached glass hole + blood smear in Containment Cell 2
		level.setBlock(origin.offset(3, -8, -8), Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(origin.offset(3, -7, -8), Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, -10, -8), stain, 3);
		level.setBlock(origin.offset(1, -10, -8), stain, 3);

		// Specimen tanks, eerie cyan lighting & desks
		level.setBlock(origin.offset(-6, -9, -10), Blocks.CAULDRON.defaultBlockState(), 3);
		level.setBlock(origin.offset(6, -9, -10), Blocks.CAULDRON.defaultBlockState(), 3);
		level.setBlock(origin.offset(-6, -9, -6), skullBlock(), 3);
		level.setBlock(origin.offset(0, -5, -10), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, -5, -5), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-6, -5, -10), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(6, -5, -6), Blocks.SOUL_LANTERN.defaultBlockState(), 3);

		// Locked Prototype Vault + Sanctuary Generator + 2 High-Tech Lab Chests!
		level.setBlock(origin.offset(0, -9, -12), CampaignManager.lockedVaultBlockState(), 3);
		SanctuaryManager.placeGeneratorAt(level, origin.offset(-7, -9, 2));
		placeLootChest(level, origin.offset(-6, -9, -11), RuinType.LAB, rand, false);
		placeLootChest(level, origin.offset(6, -9, -11), RuinType.LAB, rand, true);
		scatterRubbleAndPath(level, origin, 5, 3, rand);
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
				chest.setItem(10, new ItemStack(NocturneItems.SANATORIUM_KEY));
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
				chest.setItem(10, new ItemStack(NocturneItems.CATACOMBS_KEY));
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
			case DOCK -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_DOCK));
				chest.setItem(6, new ItemStack(NocturneItems.FLARE, 4));
				chest.setItem(20, new ItemStack(Items.LANTERN, 2));
			}
			case MINE -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_MINE));
				chest.setItem(6, new ItemStack(NocturneItems.BATTERY, 4));
				chest.setItem(20, new ItemStack(Items.IRON_INGOT, 4));
			}
			case CHECKPOINT -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_CHECKPOINT));
				chest.setItem(10, new ItemStack(NocturneItems.CLOCKTOWER_KEY));
				chest.setItem(6, new ItemStack(NocturneItems.FLARE, 5));
				chest.setItem(20, new ItemStack(NocturneItems.BATTERY, 3));
			}
			case RITUAL -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_RITUAL));
				chest.setItem(6, new ItemStack(NocturneItems.POCKET_RADIO_OFF));
				chest.setItem(20, new ItemStack(NocturneItems.CALMING_ELIXIR, 1));
			}
			case GHOSTTOWN -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_GHOSTTOWN));
				chest.setItem(6, new ItemStack(NocturneItems.GENERATOR_FUEL, 2));
				chest.setItem(18, new ItemStack(NocturneItems.CALMING_ELIXIR, 2));
				chest.setItem(20, new ItemStack(NocturneItems.ANOMALY_COMPASS));
			}
			case CATACOMBS -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_CATACOMBS));
				chest.setItem(6, new ItemStack(NocturneItems.GENERATOR_FUEL, 2));
				chest.setItem(18, new ItemStack(NocturneItems.FLARE, 5));
				chest.setItem(20, new ItemStack(NocturneItems.CALMING_ELIXIR, 2));
			}
			case CLOCKTOWER -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_CLOCKTOWER));
				chest.setItem(6, new ItemStack(NocturneItems.GENERATOR_FUEL, 2));
				chest.setItem(18, new ItemStack(NocturneItems.BATTERY, 4));
				chest.setItem(20, new ItemStack(NocturneItems.ANOMALY_COMPASS));
			}
			case CONVOY -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_CONVOY));
				chest.setItem(6, new ItemStack(NocturneItems.GENERATOR_FUEL, 3));
				chest.setItem(10, new ItemStack(NocturneItems.SANATORIUM_KEY));
				chest.setItem(18, new ItemStack(NocturneItems.CALMING_ELIXIR, 2));
				chest.setItem(20, new ItemStack(NocturneItems.ANOMALY_COMPASS));
			}
			case TOWER -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_TOWER));
				chest.setItem(6, new ItemStack(NocturneItems.GENERATOR_FUEL, 2));
				chest.setItem(10, new ItemStack(NocturneItems.MEDKIT, 1));
				chest.setItem(18, new ItemStack(NocturneItems.CALMING_ELIXIR, 2));
				chest.setItem(20, new ItemStack(NocturneItems.MAGNESIUM_FLARE, 3));
			}
			case ORPHANAGE -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_ORPHANAGE));
				chest.setItem(6, new ItemStack(NocturneItems.MEDKIT, 2));
				chest.setItem(10, new ItemStack(NocturneItems.BANDAGE, 4));
				chest.setItem(18, new ItemStack(NocturneItems.SANATORIUM_KEY));
				chest.setItem(20, new ItemStack(NocturneItems.MAGNESIUM_FLARE, 2));
			}
			case STATION -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_STATION));
				chest.setItem(6, new ItemStack(NocturneItems.MILITARY_FLASHLIGHT_OFF));
				chest.setItem(10, new ItemStack(NocturneItems.SOUND_LURE, 4));
				chest.setItem(18, new ItemStack(NocturneItems.BANDAGE, 4));
				chest.setItem(20, new ItemStack(NocturneItems.CLOCKTOWER_KEY));
			}
			case LAB -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_LAB));
				chest.setItem(6, new ItemStack(NocturneItems.MILITARY_FLASHLIGHT_OFF));
				chest.setItem(10, new ItemStack(NocturneItems.MAGNESIUM_FLARE, 4));
				chest.setItem(18, new ItemStack(NocturneItems.SOUND_LURE, 3));
				chest.setItem(20, new ItemStack(NocturneItems.MEDKIT, 2));
			}
		}
	}
}
