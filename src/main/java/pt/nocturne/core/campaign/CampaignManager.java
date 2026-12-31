package pt.nocturne.core.campaign;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import pt.nocturne.core.event.OtherworldEventManager;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class CampaignManager {
	public static final int REQUIRED_FUSES = 4;
	public static final int TOTAL_NOTES = 21;

	private static int installedFuses = 0;
	private static int unlockedVaultsCount = 0;
	private static boolean curseBroken = false;

	private static final Map<UUID, Set<String>> discoveredNotesByPlayer = new HashMap<>();
	private static final Map<UUID, Map<String, String[]>> discoveredNoteBodiesByPlayer = new HashMap<>();

	private CampaignManager() {
	}

	public static BlockState lockedVaultBlockState() {
		return BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("minecraft", "iron_block"))
			.map(Block::defaultBlockState)
			.orElse(Blocks.DEEPSLATE_BRICKS.defaultBlockState());
	}

	public static BlockState towerConsoleBlockState() {
		return BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("minecraft", "lodestone"))
			.map(Block::defaultBlockState)
			.orElse(Blocks.DEEPSLATE_BRICKS.defaultBlockState());
	}

	public static boolean isLockedVault(BlockState state) {
		Optional<Block> opt = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("minecraft", "iron_block"));
		return opt.isPresent() && state.is(opt.get());
	}

	public static boolean isTowerConsole(BlockState state) {
		Optional<Block> opt = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("minecraft", "lodestone"));
		if (opt.isPresent() && state.is(opt.get())) return true;
		Optional<Block> optLamp = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("minecraft", "redstone_lamp"));
		return optLamp.isPresent() && state.is(optLamp.get());
	}

	public static synchronized int recordNoteRead(UUID playerId, String title) {
		return recordNoteRead(playerId, title, new String[0]);
	}

	public static synchronized int recordNoteRead(UUID playerId, String title, String[] lines) {
		Set<String> notes = discoveredNotesByPlayer.computeIfAbsent(playerId, k -> new LinkedHashSet<>());
		notes.add(title);
		if (lines != null && lines.length > 0) {
			Map<String, String[]> bodies = discoveredNoteBodiesByPlayer.computeIfAbsent(playerId, k -> new LinkedHashMap<>());
			bodies.put(title, lines);
		}
		return notes.size();
	}

	public static synchronized Map<String, String[]> getDiscoveredNotesWithBody(UUID playerId) {
		return new LinkedHashMap<>(discoveredNoteBodiesByPlayer.getOrDefault(playerId, Collections.emptyMap()));
	}

	public static int getUnlockedVaultsCount() {
		return unlockedVaultsCount;
	}

	public static Set<String> getDiscoveredNotes(UUID playerId) {
		return discoveredNotesByPlayer.getOrDefault(playerId, Collections.emptySet());
	}

	public static int getInstalledFuses() {
		return installedFuses;
	}

	public static void setInstalledFuses(int value) {
		installedFuses = Math.clamp(value, 0, REQUIRED_FUSES);
	}

	public static boolean isCurseBroken() {
		return curseBroken;
	}

	public static void markCurseBroken() {
		curseBroken = true;
	}

	public static boolean tryUnlockNearbyVault(ServerLevel level, ServerPlayer player, String keyLabel) {
		BlockPos center = player.blockPosition();
		BlockPos foundVault = null;
		for (int dx = -4; dx <= 4 && foundVault == null; dx++) {
			for (int dy = -2; dy <= 3 && foundVault == null; dy++) {
				for (int dz = -4; dz <= 4; dz++) {
					BlockPos p = center.offset(dx, dy, dz);
					if (isLockedVault(level.getBlockState(p))) {
						foundVault = p;
						break;
					}
				}
			}
		}

		if (foundVault == null) {
			player.sendSystemMessage(
				Component.literal("[" + keyLabel + "] Stand within 4 blocks of a Locked Iron Vault inside the Sanatorium, Catacombs, Clocktower, or Ghost Town."),
				true
			);
			return false;
		}

		// Convert locked iron vault into a high-tier supply & Relay Fuse chest!
		level.setBlock(foundVault, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(foundVault) instanceof Container chest) {
			chest.setItem(13, new ItemStack(NocturneItems.RELAY_FUSE, 1));
			chest.setItem(11, new ItemStack(NocturneItems.CALMING_ELIXIR, 2));
			chest.setItem(15, new ItemStack(NocturneItems.GENERATOR_FUEL, 2));
			chest.setItem(4, new ItemStack(NocturneItems.BATTERY, 3));
			chest.setItem(22, new ItemStack(NocturneItems.FLARE, 4));
			chest.setItem(2, new ItemStack(Items.GOLDEN_APPLE, 1));
		}

		unlockedVaultsCount++;
		level.playSound(
			null, foundVault.getX() + 0.5, foundVault.getY() + 0.5, foundVault.getZ() + 0.5,
			NocturneSounds.VAULT_UNLOCK, SoundSource.BLOCKS,
			0.95f, 1.0f
		);
		level.sendParticles(
			ParticleTypes.SOUL_FIRE_FLAME,
			foundVault.getX() + 0.5, foundVault.getY() + 1.0, foundVault.getZ() + 0.5,
			18, 0.35, 0.4, 0.35, 0.025
		);
		player.sendSystemMessage(
			Component.literal("[Vault Unlocked] The heavy iron bolt slides open — a Transmission Relay Fuse lies inside!"),
			false
		);
		return true;
	}

	public static boolean tryInsertRelayFuse(ServerLevel level, ServerPlayer player) {
		BlockPos center = player.blockPosition();
		BlockPos consolePos = null;
		for (int dx = -5; dx <= 5 && consolePos == null; dx++) {
			for (int dy = -2; dy <= 3 && consolePos == null; dy++) {
				for (int dz = -5; dz <= 5; dz++) {
					BlockPos p = center.offset(dx, dy, dz);
					if (isTowerConsole(level.getBlockState(p))) {
						consolePos = p;
						break;
					}
				}
			}
		}

		if (consolePos == null) {
			player.sendSystemMessage(
				Component.literal("[Relay Fuse] Bring this fuse to the Signal Hill Transmission Tower Console (Lodestone) to install it (" + installedFuses + "/" + REQUIRED_FUSES + ")."),
				true
			);
			return false;
		}

		if (installedFuses >= REQUIRED_FUSES) {
			player.sendSystemMessage(Component.literal("[Tower] All 4 Relay Fuses are already online!"), true);
			return false;
		}

		installedFuses++;
		level.playSound(
			null, consolePos.getX() + 0.5, consolePos.getY() + 1.0, consolePos.getZ() + 0.5,
			NocturneSounds.TOWER_POWERUP, SoundSource.BLOCKS,
			0.85f, 0.85f + installedFuses * 0.08f
		);
		level.sendParticles(
			ParticleTypes.SOUL_FIRE_FLAME,
			consolePos.getX() + 0.5, consolePos.getY() + 1.2, consolePos.getZ() + 0.5,
			24, 0.45, 0.65, 0.45, 0.035
		);

		if (installedFuses < REQUIRED_FUSES) {
			int left = REQUIRED_FUSES - installedFuses;
			player.sendSystemMessage(
				Component.literal("[Transmission Tower] Relay Fuse installed (" + installedFuses + "/" + REQUIRED_FUSES + "). " + left + " more required to broadcast the Banishment Signal."),
				false
			);
		} else {
			// FINAL BROADCAST ACTIVATED -> Triggers Otherworld Siege & Final Boss!
			if (level.getBlockState(consolePos.above()).isAir()) {
				level.setBlock(consolePos.above(), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
			}
			player.sendSystemMessage(
				Component.literal("============================================================"),
				false
			);
			player.sendSystemMessage(
				Component.literal("  [TRANSMISSION TOWER ONLINE] BANISHMENT SIGNAL BROADCASTING!"),
				false
			);
			player.sendSystemMessage(
				Component.literal("  THE ARCHITECT OF THE FOG HAS ARRIVED TO SILENCE THE TOWER!"),
				false
			);
			player.sendSystemMessage(
				Component.literal("  Tip: Pin it with a burning Red Flare + Tactical Flashlight beam!"),
				false
			);
			player.sendSystemMessage(
				Component.literal("============================================================"),
				false
			);

			OtherworldEventManager.startOtherworldSiren(level.getServer(), 240);
			FinalBossManager.spawnFinalBoss(level, player, consolePos);
		}
		return true;
	}

	public static String getCampaignSummary(UUID playerId) {
		int notes = getDiscoveredNotes(playerId).size();
		return "[Campaign] Relay Fuses: " + installedFuses + "/" + REQUIRED_FUSES
			+ " | Vaults Opened: " + unlockedVaultsCount
			+ " | Journal Notes: " + notes + "/" + TOTAL_NOTES
			+ " | Valley Curse: " + (curseBroken ? "BROKEN (DAWN)" : "ACTIVE");
	}
}
