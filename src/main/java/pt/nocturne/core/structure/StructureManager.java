package pt.nocturne.core.structure;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
		BUNKER("Forgotten Watchpost Bunker");

		public final String displayName;

		RuinType(String displayName) {
			this.displayName = displayName;
		}
	}

	public record PlacedRuin(RuinType type, BlockPos origin) {
	}

	private static final int REGION_SIZE = 220;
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

			// 1. Auto-generate procedural horror ruins as the player explores new regions
			checkRegionGeneration(level, player);

			// 2. Play eerie Otherworld metallic drone when stepping into a ruin for the first time
			Set<BlockPos> entered = playerEnteredRuins.computeIfAbsent(player.getUUID(), k -> new HashSet<>());
			for (PlacedRuin ruin : placedRuins) {
				if (!entered.contains(ruin.origin()) && player.blockPosition().distSqr(ruin.origin()) <= 16.0 * 16.0) {
					entered.add(ruin.origin());
					level.playSound(
						null, player.getX(), player.getY(), player.getZ(),
						NocturneSounds.OTHERWORLD_DRONE, SoundSource.AMBIENT,
						0.55f, 0.90f
					);
				}
			}
		}
	}

	private static void checkRegionGeneration(ServerLevel level, ServerPlayer player) {
		int px = player.blockPosition().getX();
		int pz = player.blockPosition().getZ();

		// Keep the immediate spawn area clean
		if (Math.abs(px) < 90 && Math.abs(pz) < 90) {
			return;
		}

		int rx = Math.floorDiv(px, REGION_SIZE);
		int rz = Math.floorDiv(pz, REGION_SIZE);
		long regionKey = (((long) rx) << 32) ^ (rz & 0xffffffffL);

		if (!visitedRegions.add(regionKey)) {
			return;
		}

		// Deterministic seed per region
		Random regionRand = new Random(regionKey * 341873128712L + 132897987541L);
		if (regionRand.nextFloat() > 0.65f) {
			return;
		}

		// Place 34-54 blocks ahead of the player so they discover it emerging from the Silent Hill mist!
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

		// Skip water / oceans / extreme cliffs
		if (!level.getFluidState(origin.below()).isEmpty() || !level.getFluidState(origin).isEmpty()) {
			return;
		}
		if (surfaceY < 58 || surfaceY > 120) {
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

		int dist = (type == RuinType.CHAPEL) ? 18 : 15;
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
		}
		placedRuins.add(new PlacedRuin(type, origin.immutable()));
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

	private static void buildFoundation(ServerLevel level, BlockPos origin, int minX, int maxX, int minZ, int maxZ, Random rand) {
		for (int dx = minX; dx <= maxX; dx++) {
			for (int dz = minZ; dz <= maxZ; dz++) {
				for (int dy = -1; dy >= -5; dy--) {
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
	// 1. RUINED FOG LIGHTHOUSE (16 blocks tall, spiral steps, soul lantern beacon, supply chest)
	// ---------------------------------------------------------
	private static void buildLighthouse(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -4, 4, -4, 4, rand);

		// Clear & lay stone floor
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (Math.abs(dx) == 3 && Math.abs(dz) == 3) continue;
				level.setBlock(origin.offset(dx, 0, dz), weatheredDeepslate(rand), 3);
				for (int dy = 1; dy <= 16; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		// Tower walls (height 1 to 13)
		for (int dy = 1; dy <= 13; dy++) {
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					if (Math.abs(dx) == 3 && Math.abs(dz) == 3) continue;
					boolean isWall = (Math.abs(dx) == 3 || Math.abs(dz) == 3 || (Math.abs(dx) == 2 && Math.abs(dz) == 2));
					if (!isWall) continue;

					// Broken doorway facing South (+Z)
					if (dz == 3 && Math.abs(dx) <= 1 && dy <= 3) continue;

					// Narrow iron-barred slit windows
					if ((dy == 5 || dy == 9) && ((dx == 0 && Math.abs(dz) == 3) || (dz == 0 && Math.abs(dx) == 3))) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
						continue;
					}

					// Weathering holes near upper masonry
					if (dy >= 10 && rand.nextFloat() < 0.14f) continue;

					BlockState mat = (dy <= 4) ? weatheredDeepslate(rand) : weatheredStone(rand);
					level.setBlock(origin.offset(dx, dy, dz), mat, 3);
				}
			}
		}

		// Central pillar + spiral stone steps up to lantern deck (y = 1..12)
		int[][] spiral = {
			{1, 0}, {1, -1}, {0, -1}, {-1, -1},
			{-1, 0}, {-1, 1}, {0, 1}, {1, 1}
		};
		for (int dy = 1; dy <= 12; dy++) {
			level.setBlock(origin.offset(0, dy, 0), Blocks.SPRUCE_LOG.defaultBlockState(), 3);
			int[] s = spiral[(dy - 1) % spiral.length];
			level.setBlock(origin.offset(s[0], dy, s[1]), Blocks.STONE_BRICK_SLAB.defaultBlockState(), 3);
		}

		// Top lantern room deck (y = 13) + broken gallery (y = 14..16)
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (dx == 0 && dz == 1) continue; // step exit opening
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
					if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
						level.setBlock(origin.offset(dx, 15, dz), weatheredStone(rand), 3);
					}
				}
			}
		}

		// Eerie beacon pedestal at top
		level.setBlock(origin.offset(0, 14, 0), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, 15, 0), Blocks.SOUL_LANTERN.defaultBlockState(), 3);

		// Ground floor dim lantern & cobwebs
		level.setBlock(origin.offset(-2, 1, -1), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, 2, -1), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 3, -1), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(-2, 14, 2), Blocks.COBWEB.defaultBlockState(), 3);

		// Supply chest inside ground floor
		BlockPos chestPos = origin.offset(2, 1, -1);
		placeLootChest(level, chestPos, RuinType.LIGHTHOUSE, rand);
	}

	// ---------------------------------------------------------
	// 2. ABANDONED BRENNENBURG CHAPEL (Gothic Amnesia Stone Ruin)
	// ---------------------------------------------------------
	private static void buildChapel(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -5, 5, -6, 6, rand);

		// Floor & air volume
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				BlockState floor = (Math.abs(dx) <= 1) ? weatheredDeepslate(rand) : weatheredStone(rand);
				level.setBlock(origin.offset(dx, 0, dz), floor, 3);
				for (int dy = 1; dy <= 9; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}

		// Outer decaying gothic walls
		for (int dy = 1; dy <= 6; dy++) {
			for (int dx = -5; dx <= 5; dx++) {
				for (int dz = -6; dz <= 6; dz++) {
					boolean isWall = (Math.abs(dx) == 5 || Math.abs(dz) == 6);
					if (!isWall) continue;

					// Wide broken entrance archway on South (+Z)
					if (dz == 6 && Math.abs(dx) <= 1 && dy <= 4) continue;

					// Tall iron-barred gothic windows along side walls
					if (Math.abs(dx) == 5 && (dz == -3 || dz == 0 || dz == 3) && dy >= 2 && dy <= 4) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.IRON_BARS.defaultBlockState(), 3);
						continue;
					}

					// Crumbling top edges
					if (dy >= 5 && rand.nextFloat() < 0.35f) continue;

					level.setBlock(origin.offset(dx, dy, dz), weatheredStone(rand), 3);
				}
			}
		}

		// Interior ruined pillars & broken timber rafters
		int[] pillarZ = {-4, 0, 4};
		for (int pz : pillarZ) {
			for (int dy = 1; dy <= 6; dy++) {
				level.setBlock(origin.offset(-3, dy, pz), weatheredDeepslate(rand), 3);
				level.setBlock(origin.offset(3, dy, pz), weatheredDeepslate(rand), 3);
			}
			// Broken roof rafter spanning across
			for (int dx = -4; dx <= 4; dx++) {
				if (rand.nextFloat() < 0.70f) {
					level.setBlock(origin.offset(dx, 7, pz), Blocks.SPRUCE_LOG.defaultBlockState(), 3);
				}
			}
		}

		// Decaying wooden pews
		for (int pz = -1; pz <= 3; pz += 2) {
			level.setBlock(origin.offset(-2, 1, pz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
			level.setBlock(origin.offset(2, 1, pz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		}

		// Stone Altar at North end (-Z) with warm flickering lantern
		for (int dx = -2; dx <= 2; dx++) {
			level.setBlock(origin.offset(dx, 1, -4), weatheredDeepslate(rand), 3);
		}
		level.setBlock(origin.offset(-2, 2, -4), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, 2, -4), Blocks.SOUL_LANTERN.defaultBlockState(), 3);

		// Cobwebs in high corners
		level.setBlock(origin.offset(-4, 5, -5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(4, 5, -5), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(-4, 4, 5), Blocks.COBWEB.defaultBlockState(), 3);

		// Altar Supply Chest
		placeLootChest(level, origin.offset(0, 2, -4), RuinType.CHAPEL, rand);
	}

	// ---------------------------------------------------------
	// 3. FORGOTTEN WATCHPOST BUNKER (Silent Hill Half-Buried Outpost)
	// ---------------------------------------------------------
	private static void buildBunker(ServerLevel level, BlockPos origin, Random rand) {
		buildFoundation(level, origin, -4, 4, -4, 4, rand);

		// Carve subterranean concrete/deepslate chamber (y = -4 to 0) + surface pillbox (y = 1 to 3)
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				for (int dy = -4; dy <= 3; dy++) {
					boolean isShell = (Math.abs(dx) == 4 || Math.abs(dz) == 4 || dy == -4 || dy == 3);
					if (dy >= 0 && Math.abs(dx) == 4 && Math.abs(dz) == 4) {
						level.setBlock(origin.offset(dx, dy, dz), weatheredDeepslate(rand), 3);
						continue;
					}
					if (isShell) {
						// Surface entrance opening on South (+Z)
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

		// Ground-level floor deck with stairwell shaft down to basement
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (dx == 0 && dz >= -2 && dz <= 1) continue; // stair opening
				level.setBlock(origin.offset(dx, 0, dz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
			}
		}

		// Descending steps into the dark basement
		level.setBlock(origin.offset(0, 0, 1), Blocks.STONE_BRICK_SLAB.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, -1, 0), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, -2, -1), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(0, -3, -2), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);

		// Basement details: iron prison partition, dim lantern, cobwebs
		for (int dy = -3; dy <= -1; dy++) {
			level.setBlock(origin.offset(-2, dy, -1), Blocks.IRON_BARS.defaultBlockState(), 3);
			level.setBlock(origin.offset(-2, dy, 0), Blocks.IRON_BARS.defaultBlockState(), 3);
		}
		level.setBlock(origin.offset(2, -3, -2), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
		level.setBlock(origin.offset(2, -2, -2), Blocks.LANTERN.defaultBlockState(), 3);
		level.setBlock(origin.offset(-3, -1, -3), Blocks.COBWEB.defaultBlockState(), 3);
		level.setBlock(origin.offset(3, 2, -3), Blocks.COBWEB.defaultBlockState(), 3);

		// Basement emergency supply crate
		placeLootChest(level, origin.offset(2, -3, 2), RuinType.BUNKER, rand);
	}

	private static void placeLootChest(ServerLevel level, BlockPos pos, RuinType type, Random rand) {
		level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
		if (!(level.getBlockEntity(pos) instanceof Container chest)) {
			return;
		}

		// Guaranteed survival supplies
		chest.setItem(2, new ItemStack(NocturneItems.BATTERY, 2 + rand.nextInt(3)));
		chest.setItem(4, new ItemStack(NocturneItems.FLARE, 2 + rand.nextInt(4)));
		chest.setItem(11, new ItemStack(Items.LANTERN, 1 + rand.nextInt(2)));
		chest.setItem(15, new ItemStack(Items.BREAD, 2 + rand.nextInt(3)));

		// Ruin-specific Lore Field Notes & Rare Gear
		switch (type) {
			case LIGHTHOUSE -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_LIGHTHOUSE));
				if (rand.nextFloat() < 0.65f) {
					chest.setItem(6, new ItemStack(NocturneItems.POCKET_RADIO_OFF));
				}
			}
			case CHAPEL -> {
				chest.setItem(12, new ItemStack(NocturneItems.NOTE_CHAPEL));
				chest.setItem(14, new ItemStack(NocturneItems.NOTE_HOLLOW));
				if (rand.nextFloat() < 0.55f) {
					chest.setItem(6, new ItemStack(NocturneItems.FLASHLIGHT_OFF));
				}
			}
			case BUNKER -> {
				chest.setItem(13, new ItemStack(NocturneItems.NOTE_RADIO));
				chest.setItem(6, new ItemStack(NocturneItems.POCKET_RADIO_OFF));
				chest.setItem(20, new ItemStack(NocturneItems.BATTERY, 2));
			}
		}
	}
}
