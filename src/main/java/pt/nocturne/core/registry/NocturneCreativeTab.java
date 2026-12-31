package pt.nocturne.core.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import pt.nocturne.core.NocturneMod;

import java.lang.reflect.Method;

public final class NocturneCreativeTab {
	public static CreativeModeTab NOCTURNE_TAB;

	private NocturneCreativeTab() {
	}

	public static void register() {
		Identifier id = Identifier.fromNamespaceAndPath(NocturneMod.MOD_ID, "nocturne");
		ResourceKey<CreativeModeTab> key = ResourceKey.create(Registries.CREATIVE_MODE_TAB, id);

		CreativeModeTab.Builder builder = createBuilder()
			.title(Component.translatable("itemGroup.nocturnecore.nocturne"))
			.icon(() -> new ItemStack(NocturneItems.FLASHLIGHT_ON))
			.displayItems((params, output) -> {
				// 1. Lighting, Radio & Navigation
				output.accept(NocturneItems.FLASHLIGHT_OFF);
				output.accept(NocturneItems.MILITARY_FLASHLIGHT_OFF);
				output.accept(NocturneItems.BATTERY);
				output.accept(NocturneItems.POCKET_RADIO_OFF);
				output.accept(NocturneItems.POCKET_RADIO_ON);
				output.accept(NocturneItems.ANOMALY_COMPASS);

				// 2. Flares, Decoys & Sanctuary Power
				output.accept(NocturneItems.FLARE);
				output.accept(NocturneItems.MAGNESIUM_FLARE);
				output.accept(NocturneItems.SOUND_LURE);
				output.accept(NocturneItems.GENERATOR_FUEL);

				// 3. Medical, Sanity & Relic
				output.accept(NocturneItems.BANDAGE);
				output.accept(NocturneItems.MEDKIT);
				output.accept(NocturneItems.CALMING_ELIXIR);
				output.accept(NocturneItems.DAWN_AMULET);

				// 4. Campaign Progression & Journal
				output.accept(NocturneItems.FIELD_JOURNAL);
				output.accept(NocturneItems.SANATORIUM_KEY);
				output.accept(NocturneItems.CATACOMBS_KEY);
				output.accept(NocturneItems.CLOCKTOWER_KEY);
				output.accept(NocturneItems.RELAY_FUSE);

				// 5. All 21 Lore Field Notes
				output.accept(NocturneItems.NOTE_ARRIVAL);
				output.accept(NocturneItems.NOTE_LIGHTHOUSE);
				output.accept(NocturneItems.NOTE_CHAPEL);
				output.accept(NocturneItems.NOTE_HOLLOW);
				output.accept(NocturneItems.NOTE_RADIO);
				output.accept(NocturneItems.NOTE_SANATORIUM);
				output.accept(NocturneItems.NOTE_MANOR);
				output.accept(NocturneItems.NOTE_CRYPT);
				output.accept(NocturneItems.NOTE_CABIN);
				output.accept(NocturneItems.NOTE_DOCK);
				output.accept(NocturneItems.NOTE_MINE);
				output.accept(NocturneItems.NOTE_CHECKPOINT);
				output.accept(NocturneItems.NOTE_RITUAL);
				output.accept(NocturneItems.NOTE_GHOSTTOWN);
				output.accept(NocturneItems.NOTE_CATACOMBS);
				output.accept(NocturneItems.NOTE_CLOCKTOWER);
				output.accept(NocturneItems.NOTE_CONVOY);
				output.accept(NocturneItems.NOTE_TOWER);
				output.accept(NocturneItems.NOTE_ORPHANAGE);
				output.accept(NocturneItems.NOTE_STATION);
				output.accept(NocturneItems.NOTE_LAB);
			});

		NOCTURNE_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, key, builder.build());
	}

	private static CreativeModeTab.Builder createBuilder() {
		// Prefer Fabric API paginated tab builder (tries 26.x Mojang-mapped & legacy names)
		String[] fabricBuilders = {
			"net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab",
			"net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup"
		};
		for (String clsName : fabricBuilders) {
			try {
				Class<?> cls = Class.forName(clsName);
				Method m = cls.getMethod("builder");
				Object result = m.invoke(null);
				if (result instanceof CreativeModeTab.Builder b) {
					return b;
				}
			} catch (Throwable ignored) {
			}
		}
		return CreativeModeTab.builder(CreativeModeTab.Row.TOP, 6);
	}
}
