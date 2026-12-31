package pt.nocturne.core.client;

import net.minecraft.network.chat.Component;
import pt.nocturne.core.campaign.CampaignManager;
import pt.nocturne.core.structure.StructureManager;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class NocturneClientUi {
	private NocturneClientUi() {
	}

	public static boolean openFieldNoteScreen(String title, String[] lines, int archivedCount) {
		StringBuilder page = new StringBuilder();
		page.append("§4§l").append(title).append("§r\n");
		page.append("§8────────────────────§r\n\n");
		for (String line : lines) {
			page.append("§0").append(line).append("\n\n");
		}
		page.append("§8[Journal: ").append(archivedCount).append("/").append(CampaignManager.TOTAL_NOTES).append(" Archived]");

		List<Component> pages = new ArrayList<>();
		pages.add(Component.literal(page.toString()));
		return openNativeBookView(pages);
	}

	public static boolean openFieldJournalScreen(UUID playerId) {
		List<Component> pages = new ArrayList<>();
		Map<String, String[]> archived = CampaignManager.getDiscoveredNotesWithBody(playerId);

		// Page 1: Cover & Live Campaign Status
		StringBuilder p1 = new StringBuilder();
		p1.append("§4§lNOCTURNE FIELD JOURNAL§r\n");
		p1.append("§8════════════════════§r\n\n");
		p1.append("§0§lRelay Fuses: §r§1").append(CampaignManager.getInstalledFuses()).append("/").append(CampaignManager.REQUIRED_FUSES).append("\n");
		p1.append("§0§lVaults Opened: §r§2").append(CampaignManager.getUnlockedVaultsCount()).append("\n");
		p1.append("§0§lNotes Archived: §r§5").append(archived.size()).append("/").append(CampaignManager.TOTAL_NOTES).append("\n");
		p1.append("§0§lSites Found: §r§6").append(StructureManager.getPlacedRuins().size()).append("\n");
		p1.append("§0§lValley Curse: §r").append(CampaignManager.isCurseBroken() ? "§2BROKEN" : "§4ACTIVE").append("\n\n");
		p1.append("§8§oObjective:\n");
		p1.append("§0Find Vault Keys, open locked Iron Vaults, collect 4 Relay Fuses, and power the Signal Hill Transmission Tower.");
		pages.add(Component.literal(p1.toString()));

		// Page 2: Psychological Bestiary Survival Manual
		StringBuilder p2 = new StringBuilder();
		p2.append("§4§lBESTIARY SURVIVAL GUIDE§r\n");
		p2.append("§8────────────────────§r\n");
		p2.append("§0§l• Watcher:§r Hold light on it or hide crouched in darkness.\n");
		p2.append("§0§l• Hollow:§r Blind; hunts sprints & loud radio. Burn with light.\n");
		p2.append("§0§l• Mimic:§r Fake survivor. Don't turn your back!\n");
		p2.append("§0§l• Shade:§r Snuffs torches. Freezes under beam/flare.\n");
		p2.append("§0§l• Bell-Ringer & Architect:§r Pin with Red/Magnesium Flare + Flashlight beam!");
		pages.add(Component.literal(p2.toString()));

		// Page 3: Tactical Gear & Sanctuaries
		StringBuilder p3 = new StringBuilder();
		p3.append("§4§lTACTICAL SURVIVAL§r\n");
		p3.append("§8────────────────────§r\n");
		p3.append("§0§l• Bleeding:§r Wrap fast with Bandage or Medkit.\n");
		p3.append("§0§l• Sanctuaries:§r Fuel Blast Furnace Generators for 5m safe zones.\n");
		p3.append("§0§l• MK-II Light:§r EMP-shielded (Shift+RC to recharge).\n");
		p3.append("§0§l• Sound Lure:§r Draws monsters 30m away.\n");
		p3.append("§0§l• Magnesium Flare:§r Stuns bosses & triples light burn!");
		pages.add(Component.literal(p3.toString()));

		// Pages 4+: Every Archived Field Note in Full!
		if (archived.isEmpty()) {
			pages.add(Component.literal("§8§lARCHIVED FIELD NOTES§r\n§8────────────────────§r\n\n§0No Field Notes archived yet.\n\nRight-Click any Field Note you discover in ruins and megastructures to permanently record it in this journal."));
		} else {
			for (Map.Entry<String, String[]> entry : archived.entrySet()) {
				StringBuilder np = new StringBuilder();
				np.append("§4§l").append(entry.getKey()).append("§r\n");
				np.append("§8────────────────────§r\n");
				for (String line : entry.getValue()) {
					np.append("§0").append(line).append("\n\n");
				}
				pages.add(Component.literal(np.toString()));
			}
		}

		return openNativeBookView(pages);
	}

	private static boolean openNativeBookView(List<Component> pages) {
		try {
			Class<?> mcClass = Class.forName("net.minecraft.client.Minecraft");
			Method getInstance = mcClass.getMethod("getInstance");
			Object mc = getInstance.invoke(null);
			if (mc == null) return false;

			Class<?> screenClass = Class.forName("net.minecraft.client.gui.screens.Screen");
			Class<?> bookViewClass = Class.forName("net.minecraft.client.gui.screens.inventory.BookViewScreen");
			Class<?> bookAccessClass = Class.forName("net.minecraft.client.gui.screens.inventory.BookViewScreen$BookAccess");

			Constructor<?> accessCtor = bookAccessClass.getConstructor(List.class);
			Object bookAccess = accessCtor.newInstance(pages);

			Object screen;
			try {
				Constructor<?> viewCtor = bookViewClass.getConstructor(bookAccessClass);
				screen = viewCtor.newInstance(bookAccess);
			} catch (NoSuchMethodException e) {
				Constructor<?> viewCtor2 = bookViewClass.getConstructor(bookAccessClass, boolean.class);
				screen = viewCtor2.newInstance(bookAccess, false);
			}

			Method setScreen = mcClass.getMethod("setScreen", screenClass);
			setScreen.invoke(mc, screen);
			return true;
		} catch (Throwable ignored) {
			return false;
		}
	}
}
