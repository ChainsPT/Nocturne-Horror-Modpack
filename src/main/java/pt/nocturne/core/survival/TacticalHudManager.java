package pt.nocturne.core.survival;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import pt.nocturne.core.campaign.CampaignManager;
import pt.nocturne.core.campaign.FinalBossManager;
import pt.nocturne.core.event.NocturneSharedState;
import pt.nocturne.core.flashlight.FlashlightItem;
import pt.nocturne.core.radio.PocketRadioManager;
import pt.nocturne.core.registry.NocturneItems;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class TacticalHudManager {
	private static final Set<UUID> hudDisabledPlayers = new HashSet<>();
	private static int tickCounter = 0;

	private TacticalHudManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(TacticalHudManager::onServerTick);
	}

	public static void setHudEnabled(UUID playerId, boolean enabled) {
		if (enabled) {
			hudDisabledPlayers.remove(playerId);
		} else {
			hudDisabledPlayers.add(playerId);
		}
	}

	public static boolean isHudEnabled(UUID playerId) {
		return !hudDisabledPlayers.contains(playerId);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		if (tickCounter % 15 != 0) return;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) continue;

			// Sync Dawn Amulet passive protection state to TensionEngine
			NocturneSharedState.setPlayerHasDawnAmulet(player.getUUID(), hasItem(player, NocturneItems.DAWN_AMULET));

			if (!isHudEnabled(player.getUUID())) continue;

			// Do not overwrite active Pocket Radio close-range static warning while player holds radio
			boolean holdingRadio = player.getMainHandItem().is(NocturneItems.POCKET_RADIO_ON)
				|| player.getOffhandItem().is(NocturneItems.POCKET_RADIO_ON);
			if (holdingRadio && PocketRadioManager.isRadioLoud(player)) {
				continue;
			}

			ItemStack flashStack = findFlashlight(player);
			boolean holdingNocturneGear = isNocturneGear(player.getMainHandItem()) || isNocturneGear(player.getOffhandItem());
			boolean bleeding = NocturneSharedState.isPlayerBleeding(player.getUUID());
			boolean importantEvent = bleeding
				|| NocturneSharedState.isOtherworldActive()
				|| NocturneSharedState.isBloodFogActive()
				|| FinalBossManager.isBossActive()
				|| NocturneSharedState.isPlayerInSanctuary(player.getUUID());

			if (!holdingNocturneGear && !importantEvent) continue;

			StringBuilder sb = new StringBuilder();
			if (!flashStack.isEmpty()) {
				int max = Math.max(1, flashStack.getMaxDamage());
				int pct = Math.clamp(Math.round((1.0f - (float) flashStack.getDamageValue() / max) * 100.0f), 0, 100);
				boolean isMil = flashStack.getItem() instanceof MilitaryFlashlightItem;
				String stateTag = flashStack.is(NocturneItems.FLASHLIGHT_DEAD) ? "EMP!"
					: ((flashStack.is(NocturneItems.FLASHLIGHT_ON) || flashStack.is(NocturneItems.MILITARY_FLASHLIGHT_ON)) ? "ON" : "OFF");
				sb.append(isMil ? "§bMK-II " : "§eBAT ").append(pct).append("% (").append(stateTag).append(")§r");
			}

			if (PocketRadioManager.hasActiveRadio(player)) {
				if (sb.length() > 0) sb.append(" §8|§r ");
				sb.append(PocketRadioManager.isRadioLoud(player) ? "§cRADIO: STATIC§r" : "§7RADIO: CLEAR§r");
			}

			if (sb.length() > 0) sb.append(" §8|§r ");
			sb.append("§bFUSES ").append(CampaignManager.getInstalledFuses()).append("/").append(CampaignManager.REQUIRED_FUSES).append("§r");

			if (bleeding) {
				sb.append(" §8|§r §4§lBLEEDING!§r");
			}
			if (FinalBossManager.isBossActive()) {
				sb.append(" §8|§r §4ARCHITECT ").append(FinalBossManager.getBossHealthPercent(level)).append("%§r");
			} else if (NocturneSharedState.isPlayerInSanctuary(player.getUUID())) {
				sb.append(" §8|§r §aSANCTUARY SAFE§r");
			} else if (NocturneSharedState.isOtherworldActive()) {
				sb.append(" §8|§r §4OTHERWORLD§r");
			} else if (NocturneSharedState.isBloodFogActive()) {
				sb.append(" §8|§r §cBLOOD FOG§r");
			}

			player.sendSystemMessage(Component.literal(sb.toString()), true);
		}
	}

	private static boolean isNocturneGear(ItemStack stack) {
		if (stack.isEmpty()) return false;
		return stack.getItem() instanceof FlashlightItem
			|| stack.getItem() instanceof MilitaryFlashlightItem
			|| stack.is(NocturneItems.MAGNESIUM_FLARE)
			|| stack.is(NocturneItems.MAGNESIUM_FLARE_LIT)
			|| stack.is(NocturneItems.SOUND_LURE)
			|| stack.is(NocturneItems.BANDAGE)
			|| stack.is(NocturneItems.MEDKIT)
			|| stack.is(NocturneItems.FLARE)
			|| stack.is(NocturneItems.FLARE_LIT)
			|| stack.is(NocturneItems.POCKET_RADIO_ON)
			|| stack.is(NocturneItems.POCKET_RADIO_OFF)
			|| stack.is(NocturneItems.ANOMALY_COMPASS)
			|| stack.is(NocturneItems.FIELD_JOURNAL)
			|| stack.is(NocturneItems.RELAY_FUSE)
			|| stack.is(NocturneItems.DAWN_AMULET);
	}

	private static ItemStack findFlashlight(ServerPlayer player) {
		if (player.getMainHandItem().getItem() instanceof MilitaryFlashlightItem || player.getMainHandItem().getItem() instanceof FlashlightItem) return player.getMainHandItem();
		if (player.getOffhandItem().getItem() instanceof MilitaryFlashlightItem || player.getOffhandItem().getItem() instanceof FlashlightItem) return player.getOffhandItem();
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.getItem() instanceof MilitaryFlashlightItem || s.getItem() instanceof FlashlightItem) return s;
		}
		return ItemStack.EMPTY;
	}

	private static boolean hasItem(ServerPlayer player, net.minecraft.world.item.Item item) {
		if (player.getOffhandItem().is(item)) return true;
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (inv.getItem(i).is(item)) return true;
		}
		return false;
	}
}
