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
import pt.nocturne.core.survival.AnomalyCompassItem;
import pt.nocturne.core.survival.CalmingElixirItem;
import pt.nocturne.core.survival.GeneratorFuelItem;

import java.util.function.Function;

public final class NocturneItems {
	public static final int MAX_BATTERY = 600;
	public static final int FLARE_BURN_SECS = 45;

	public static Item FLASHLIGHT_OFF;
	public static Item FLASHLIGHT_ON;
	public static Item FLASHLIGHT_DEAD;
	public static Item BATTERY;
	public static Item POCKET_RADIO_OFF;
	public static Item POCKET_RADIO_ON;
	public static Item FLARE;
	public static Item FLARE_LIT;

	// New v3.0 Survival Gear
	public static Item CALMING_ELIXIR;
	public static Item ANOMALY_COMPASS;
	public static Item GENERATOR_FUEL;

	// 17 Lore Field Notes
	public static Item NOTE_ARRIVAL;
	public static Item NOTE_LIGHTHOUSE;
	public static Item NOTE_CHAPEL;
	public static Item NOTE_HOLLOW;
	public static Item NOTE_RADIO;
	public static Item NOTE_SANATORIUM;
	public static Item NOTE_MANOR;
	public static Item NOTE_CRYPT;
	public static Item NOTE_CABIN;
	public static Item NOTE_DOCK;
	public static Item NOTE_MINE;
	public static Item NOTE_CHECKPOINT;
	public static Item NOTE_RITUAL;
	public static Item NOTE_GHOSTTOWN;
	public static Item NOTE_CATACOMBS;
	public static Item NOTE_CLOCKTOWER;
	public static Item NOTE_CONVOY;

	private NocturneItems() {
	}

	public static void register() {
		FLASHLIGHT_OFF = registerItem("flashlight_off", props -> new FlashlightItem(props.durability(MAX_BATTERY), FlashlightItem.State.OFF));
		FLASHLIGHT_ON = registerItem("flashlight_on", props -> new FlashlightItem(props.durability(MAX_BATTERY), FlashlightItem.State.ON));
		FLASHLIGHT_DEAD = registerItem("flashlight_dead", props -> new FlashlightItem(props.durability(MAX_BATTERY), FlashlightItem.State.DEAD));
		BATTERY = registerItem("battery", props -> new BatteryItem(props.stacksTo(16)));
		POCKET_RADIO_OFF = registerItem("pocket_radio_off", props -> new PocketRadioItem(props.stacksTo(1), false));
		POCKET_RADIO_ON = registerItem("pocket_radio_on", props -> new PocketRadioItem(props.stacksTo(1), true));
		FLARE = registerItem("flare", props -> new FlareItem(props.stacksTo(8), false));
		FLARE_LIT = registerItem("flare_lit", props -> new FlareItem(props.durability(FLARE_BURN_SECS), true));

		CALMING_ELIXIR = registerItem("calming_elixir", props -> new CalmingElixirItem(props.stacksTo(4)));
		ANOMALY_COMPASS = registerItem("anomaly_compass", props -> new AnomalyCompassItem(props.stacksTo(1)));
		GENERATOR_FUEL = registerItem("generator_fuel", props -> new GeneratorFuelItem(props.stacksTo(8)));

		NOTE_ARRIVAL = registerItem("field_note_arrival", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #01 — ARRIVAL IN THE FOG",
			"The ash never stops falling here, and open torches die in the rain.",
			"Keep your flashlight charged — if it short-circuits, smack it (Right-Click).",
			"When the pocket radio starts to hiss, something is already within 28 paces.",
			"Use an Anomaly Compass to locate Ghost Towns, Catacombs, Clocktowers, and Sanctuaries."));
		NOTE_LIGHTHOUSE = registerItem("field_note_lighthouse", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #02 — LIGHTHOUSE KEEPER'S LOG",
			"Oct 14: The tall silhouette returned to the edge of the mist tonight.",
			"It freezes the instant you look straight at it, but do not stare in the dark.",
			"Hold your beam on it to force it back — or throw a red flare if your light dies.",
			"If you crouch in shadow with every light extinguished, it eventually forgets you."));
		NOTE_CHAPEL = registerItem("field_note_chapel", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #03 — NOTES ON THE DARKNESS",
			"The shadows inside this chapel seem to breathe when my mind frays.",
			"Looking straight at the anomalies fractures sanity faster than pitch darkness.",
			"Warm lantern fire, Calming Elixir, and powered Sanctuary Generators steady the mind.",
			"Do not trust footsteps at your back when the air turns the color of rust."));
		NOTE_HOLLOW = registerItem("field_note_hollow", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #04 — WHAT HUNTS BY SOUND",
			"There is a second thing out here. Blind, hunched, breathing like wet gravel.",
			"We call it The Hollow. It cannot see you crouch, but it hears every sprint and jump.",
			"Worse: a loud Pocket Radio draws it straight to your throat. Switch it off if it's close.",
			"Only bright light burns it back — if your flashlight fails near it, run or drop a flare."));
		NOTE_RADIO = registerItem("field_note_radio", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #05 — FREQUENCY 104.7",
			"The watchpost crew vanished three winters ago, leaving only crates and static.",
			"Both anomalies react to opposite instincts: darkness hides you from The Watcher,",
			"while light and silence keep The Hollow at bay. Never waste your last battery.",
			"If you hear iron groaning in the fog, check your supplies and keep moving."));
		NOTE_SANATORIUM = registerItem("field_note_sanatorium", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #06 — BROOKHAVEN WARD 4 LEDGER",
			"Nov 03: Even the livestock outside the courtyard have stopped making noise.",
			"At dusk they freeze in place and turn their heads together to watch the windows.",
			"Dr. Vance claims the fog has infected every living creature in the valley.",
			"Patient 19 locked himself in Cell 3 with four flares and refused to open the bars."));
		NOTE_MANOR = registerItem("field_note_manor", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #07 — BRENNENBURG CELLAR ENTRY",
			"I barricaded the lower cellar after hearing something drag itself across the library.",
			"My eyes play tricks on me — the shadows in the corners twitch when my lantern flickers.",
			"Keep a lantern burning at your back; the monsters outside despise direct blinding light.",
			"If your beam cuts out in the dark, every creature nearby senses your helplessness at once."));
		NOTE_CRYPT = registerItem("field_note_crypt", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #08 — GRAVEDIGGER'S WARNING",
			"The dead beneath this ground no longer groan as they approach through the mist.",
			"They walk in absolute silence until they are seven paces from your spine.",
			"A burning red flare on the cobblestones still forces them back — always carry two.",
			"Do not linger in the crypt after midnight without checking your battery charge."));
		NOTE_CABIN = registerItem("field_note_cabin", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #09 — HUNTER'S LAST PAGE",
			"I followed a pale sheep standing motionless in the ash ten yards from my porch.",
			"Black smoke was curling off its wool. When my flashlight hit its eyes, it whispered",
			"and dissolved into nothing but cold soot. Not everything breathing in this mist is real.",
			"I am leaving my spare batteries in the crate and heading south before the next storm."));
		NOTE_DOCK = registerItem("field_note_dock", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #10 — HARBOR MASTER'S FINAL ENTRY",
			"The last ferry left Toluca Pier six days ago and never reached the opposite shore.",
			"Its horn still echoes across the black water whenever the storm rolls in.",
			"The trees along the ridge have shed every leaf into grey ash.",
			"Take the flares from the boathouse crate — the lamp at the end of the dock won't last."));
		NOTE_MINE = registerItem("field_note_mine", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #11 — SHIFT FOREMAN'S LAST WARNING",
			"We blasted through into an older stone gallery at Shaft 4 and sealed the timbers immediately.",
			"Our electric lamps shorted out all at once down there, and the radios screamed nonstop.",
			"Pale Crawlers dropped from the ceiling behind the last cart. Do not sprint on the gravel.",
			"Crouch, kill your radio, and save a red flare for the tunnel mouth."));
		NOTE_CHECKPOINT = registerItem("field_note_checkpoint", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #12 — EVACUATION ORDER 09",
			"ALL PERSONNEL: Perimeter Checkpoint Bravo is officially abandoned as of 02:00.",
			"Visibility dropped below twenty meters. Do not rely on open flame outdoors in the rain.",
			"Surplus batteries and signal flares have been left in the guardhouse locker.",
			"If the sky turns the color of rust, take shelter beside a powered Sanctuary Generator."));
		NOTE_RITUAL = registerItem("field_note_ritual", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #13 — THE VALLEY'S OLDER NAME",
			"The standing stones in this clearing predate the chapel, the manor, and the town itself.",
			"Grass refuses to stay green wherever the ash settles; even the wells lead nowhere good.",
			"Whoever carved these monoliths hung iron chains to keep something bound to the fog.",
			"Every link is rusted through now."));
		NOTE_GHOSTTOWN = registerItem("field_note_ghosttown", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #14 — MAYOR'S EMERGENCY BROADCAST",
			"Do NOT approach lone survivors standing silently in the streetlamps of Silent Hollow.",
			"We watched Marcus walk up to one at the crossroads. When he turned his back, it laughed",
			"and tore straight through the clinic doors. We call them Mimics.",
			"Keep the Watch Office Diesel Generator fueled — it is the only safe light left in town."));
		NOTE_CATACOMBS = registerItem("field_note_catacombs", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #15 — CATACOMBS EXPEDITION LOG",
			"Something called The Shade stalks these lower corridors and snuffs out every torch it passes.",
			"Only a direct flashlight beam or a burning red flare freezes it in its tracks.",
			"Worse still, Crawlers nest in the damp bone alcoves below the main hall.",
			"Never try to sleep down here during a storm — the nightmares do not stay in your head."));
		NOTE_CLOCKTOWER = registerItem("field_note_clocktower", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #16 — BELL-KEEPER'S CONFESSION",
			"The great bronze bell stopped keeping time the night the air-raid siren first wailed.",
			"Now HE carries its echo through the fog — a towering iron executioner we call The Bell-Ringer.",
			"Your Pocket Radio will scream from nearly fifty paces away before you even see his silhouette.",
			"Pin him under both a burning Red Flare and your Flashlight beam to banish him into ash."));
		NOTE_CONVOY = registerItem("field_note_convoy", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #17 — CONVOY DELTA BLACK BOX",
			"23:41 — Air-raid siren sounded out of nowhere. Sky shifted crimson. Both trucks lost ignition.",
			"23:44 — Perimeter flares holding back The Hollow, but something huge is marching down the road.",
			"23:47 — Left the Anomaly Compass, Calming Elixir, and Generator Fuel in the rear crate.",
			"If you find this wreckage, refuel the nearest town generator before the next siren."));
	}

	private static Item registerItem(String name, Function<Item.Properties, Item> factory) {
		Identifier id = Identifier.fromNamespaceAndPath(NocturneMod.MOD_ID, name);
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
		Item.Properties props = new Item.Properties().setId(key);
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props));
	}
}
