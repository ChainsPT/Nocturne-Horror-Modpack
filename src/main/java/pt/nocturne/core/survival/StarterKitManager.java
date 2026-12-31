package pt.nocturne.core.survival;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class StarterKitManager {
	private static final Set<UUID> checkedThisSession = new HashSet<>();

	private StarterKitManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(StarterKitManager::onServerTick);
	}

	private static void onServerTick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			UUID id = player.getUUID();
			if (checkedThisSession.contains(id)) continue;
			if (player.tickCount < 20) continue;

			checkedThisSession.add(id);
			if (!player.isCreative() && !player.isSpectator() && isInventoryEmpty(player)) {
				grantStarterKit(player);
			}
		}
	}

	public static void grantStarterKit(ServerPlayer player) {
		player.addItem(new ItemStack(NocturneItems.FLASHLIGHT_OFF));
		player.addItem(new ItemStack(NocturneItems.BATTERY, 2));
		player.addItem(new ItemStack(NocturneItems.POCKET_RADIO_ON));
		player.addItem(new ItemStack(NocturneItems.FLARE, 2));
		player.addItem(new ItemStack(NocturneItems.FIELD_JOURNAL));
		player.addItem(new ItemStack(NocturneItems.NOTE_ARRIVAL));

		player.level().playSound(
			null, player.getX(), player.getY(), player.getZ(),
			NocturneSounds.OTHERWORLD_DRONE, SoundSource.AMBIENT,
			0.22f, 0.95f
		);
		player.sendSystemMessage(
			Component.literal("[Nocturne] You wake in the fog with a Flashlight, Pocket Radio, Flares, Field Journal, and Field Note #01."),
			false
		);
	}

	private static boolean isInventoryEmpty(ServerPlayer player) {
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (!inv.getItem(i).isEmpty()) return false;
		}
		return true;
	}
}
