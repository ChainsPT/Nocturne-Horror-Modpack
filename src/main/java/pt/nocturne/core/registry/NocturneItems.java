package pt.nocturne.core.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import pt.nocturne.core.NocturneMod;
import pt.nocturne.core.flare.FlareItem;
import pt.nocturne.core.flashlight.BatteryItem;
import pt.nocturne.core.flashlight.FlashlightItem;
import pt.nocturne.core.lore.FieldNoteItem;
import pt.nocturne.core.radio.PocketRadioItem;

import java.util.function.Function;

public final class NocturneItems {
	public static final int MAX_BATTERY = 600;     // ~10 minutes of continuous flashlight beam
	public static final int FLARE_BURN_SECS = 45;  // 45 seconds of intense crimson flare light

	public static Item FLASHLIGHT_OFF;
	public static Item FLASHLIGHT_ON;
	public static Item FLASHLIGHT_DEAD;
	public static Item BATTERY;
	public static Item POCKET_RADIO_OFF;
	public static Item POCKET_RADIO_ON;
	public static Item FLARE;
	public static Item FLARE_LIT;

	public static Item NOTE_ARRIVAL;
	public static Item NOTE_LIGHTHOUSE;
	public static Item NOTE_CHAPEL;
	public static Item NOTE_HOLLOW;
	public static Item NOTE_RADIO;

	private NocturneItems() {
	}

	public static void register() {
		FLASHLIGHT_OFF = registerItem(
			"flashlight_off",
			props -> new FlashlightItem(props.durability(MAX_BATTERY), FlashlightItem.State.OFF)
		);
		FLASHLIGHT_ON = registerItem(
			"flashlight_on",
			props -> new FlashlightItem(props.durability(MAX_BATTERY), FlashlightItem.State.ON)
		);
		FLASHLIGHT_DEAD = registerItem(
			"flashlight_dead",
			props -> new FlashlightItem(props.durability(MAX_BATTERY), FlashlightItem.State.DEAD)
		);
		BATTERY = registerItem(
			"battery",
			props -> new BatteryItem(props.stacksTo(16))
		);
		POCKET_RADIO_OFF = registerItem(
			"pocket_radio_off",
			props -> new PocketRadioItem(props.stacksTo(1), false)
		);
		POCKET_RADIO_ON = registerItem(
			"pocket_radio_on",
			props -> new PocketRadioItem(props.stacksTo(1), true)
		);
		FLARE = registerItem(
			"flare",
			props -> new FlareItem(props.stacksTo(8), false)
		);
		FLARE_LIT = registerItem(
			"flare_lit",
			props -> new FlareItem(props.durability(FLARE_BURN_SECS), true)
		);

		NOTE_ARRIVAL = registerItem(
			"field_note_arrival",
			props -> new FieldNoteItem(
				props.stacksTo(1),
				"FIELD NOTE #01 — ARRIVAL IN THE FOG",
				"The ash never stops falling here, and open torches die in the rain.",
				"Keep your flashlight charged — if it short-circuits, smack it (Right-Click).",
				"When the pocket radio starts to hiss, something is already within 28 paces.",
				"Search ruined lighthouses, chapels, and watchposts for batteries and flares."
			)
		);
		NOTE_LIGHTHOUSE = registerItem(
			"field_note_lighthouse",
			props -> new FieldNoteItem(
				props.stacksTo(1),
				"FIELD NOTE #02 — LIGHTHOUSE KEEPER'S LOG",
				"Oct 14: The tall silhouette returned to the edge of the mist tonight.",
				"It freezes the instant you look straight at it, but do not stare in the dark.",
				"Hold your beam on it to force it back — or throw a red flare if your light dies.",
				"If you crouch in shadow with every light extinguished, it eventually forgets you."
			)
		);
		NOTE_CHAPEL = registerItem(
			"field_note_chapel",
			props -> new FieldNoteItem(
				props.stacksTo(1),
				"FIELD NOTE #03 — NOTES ON THE DARKNESS",
				"The shadows inside this chapel seem to breathe when my mind frays.",
				"Looking straight at the anomalies fractures sanity faster than pitch darkness.",
				"Warm lantern fire and burning flares steady the heart when whispers start behind you.",
				"Do not trust footsteps at your back when the air turns the color of rust."
			)
		);
		NOTE_HOLLOW = registerItem(
			"field_note_hollow",
			props -> new FieldNoteItem(
				props.stacksTo(1),
				"FIELD NOTE #04 — WHAT HUNTS BY SOUND",
				"There is a second thing out here. Blind, hunched, breathing like wet gravel.",
				"We call it The Hollow. It cannot see you crouch, but it hears every sprint and jump.",
				"Worse: a loud Pocket Radio draws it straight to your throat. Switch it off if it's close.",
				"Only bright light burns it back — if your flashlight fails near it, run or drop a flare."
			)
		);
		NOTE_RADIO = registerItem(
			"field_note_radio",
			props -> new FieldNoteItem(
				props.stacksTo(1),
				"FIELD NOTE #05 — FREQUENCY 104.7",
				"The watchpost crew vanished three winters ago, leaving only crates and static.",
				"Both anomalies react to opposite instincts: darkness hides you from The Watcher,",
				"while light and silence keep The Hollow at bay. Never waste your last battery.",
				"If you hear iron groaning in the fog, check your supplies and keep moving."
			)
		);
	}

	private static Item registerItem(String name, Function<Item.Properties, Item> factory) {
		Identifier id = Identifier.fromNamespaceAndPath(NocturneMod.MOD_ID, name);
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
		Item.Properties props = new Item.Properties().setId(key);
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props));
	}
}
