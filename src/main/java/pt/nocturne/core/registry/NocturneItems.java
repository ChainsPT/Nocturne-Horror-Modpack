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
	public static Item NOTE_SANATORIUM;
	public static Item NOTE_MANOR;
	public static Item NOTE_CRYPT;
	public static Item NOTE_CABIN;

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
				"Search ruined lighthouses, chapels, sanatoriums, and manors for supplies."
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
		NOTE_SANATORIUM = registerItem(
			"field_note_sanatorium",
			props -> new FieldNoteItem(
				props.stacksTo(1),
				"FIELD NOTE #06 — BROOKHAVEN WARD 4 LEDGER",
				"Nov 03: Even the livestock outside the courtyard have stopped making noise.",
				"At dusk they freeze in place and turn their heads together to watch the windows.",
				"Dr. Vance claims the fog has infected every living creature in the valley.",
				"Patient 19 locked himself in Cell 3 with four flares and refused to open the bars."
			)
		);
		NOTE_MANOR = registerItem(
			"field_note_manor",
			props -> new FieldNoteItem(
				props.stacksTo(1),
				"FIELD NOTE #07 — BRENNENBURG CELLAR ENTRY",
				"I barricaded the lower cellar after hearing something drag itself across the library.",
				"My eyes play tricks on me — the shadows in the corners twitch when my lantern flickers.",
				"Keep a lantern burning at your back; the monsters outside despise direct blinding light.",
				"If your beam cuts out in the dark, every creature nearby senses your helplessness at once."
			)
		);
		NOTE_CRYPT = registerItem(
			"field_note_crypt",
			props -> new FieldNoteItem(
				props.stacksTo(1),
				"FIELD NOTE #08 — GRAVEDIGGER'S WARNING",
				"The dead beneath this ground no longer groan as they approach through the mist.",
				"They walk in absolute silence until they are seven paces from your spine.",
				"A burning red flare on the cobblestones still forces them back — always carry two.",
				"Do not linger in the crypt after midnight without checking your battery charge."
			)
		);
		NOTE_CABIN = registerItem(
			"field_note_cabin",
			props -> new FieldNoteItem(
				props.stacksTo(1),
				"FIELD NOTE #09 — HUNTER'S LAST PAGE",
				"I followed a pale sheep standing motionless in the ash ten yards from my porch.",
				"Black smoke was curling off its wool. When my flashlight hit its eyes, it whispered",
				"and dissolved into nothing but cold soot. Not everything breathing in this mist is real.",
				"I am leaving my spare batteries in the crate and heading south before the next storm."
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
