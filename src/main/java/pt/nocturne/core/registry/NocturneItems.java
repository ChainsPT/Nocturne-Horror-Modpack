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
import pt.nocturne.core.campaign.DawnAmuletItem;
import pt.nocturne.core.campaign.FieldJournalItem;
import pt.nocturne.core.campaign.RelayFuseItem;
import pt.nocturne.core.campaign.VaultKeyItem;
import pt.nocturne.core.survival.BandageItem;
import pt.nocturne.core.survival.GeneratorFuelItem;
import pt.nocturne.core.survival.MagnesiumFlareItem;
import pt.nocturne.core.survival.MedkitItem;
import pt.nocturne.core.survival.MilitaryFlashlightItem;
import pt.nocturne.core.survival.SoundLureItem;

import java.util.function.Function;

public final class NocturneItems {
	public static final int MAX_BATTERY = 600;
	public static final int FLARE_BURN_SECS = 45;
	public static final int MILITARY_BATTERY = 1800; // 30 minutes & EMP-shielded!
	public static final int MAGNESIUM_BURN_SECS = 75;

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

	// v3.1 Campaign & Journal Gear
	public static Item SANATORIUM_KEY;
	public static Item CATACOMBS_KEY;
	public static Item CLOCKTOWER_KEY;
	public static Item RELAY_FUSE;
	public static Item FIELD_JOURNAL;
	public static Item DAWN_AMULET;

	// v3.2 Medical & Tier 2 Tactical Gear
	public static Item BANDAGE;
	public static Item MEDKIT;
	public static Item MILITARY_FLASHLIGHT_OFF;
	public static Item MILITARY_FLASHLIGHT_ON;
	public static Item MAGNESIUM_FLARE;
	public static Item MAGNESIUM_FLARE_LIT;
	public static Item SOUND_LURE;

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
	public static Item NOTE_TOWER;
	public static Item NOTE_ORPHANAGE;
	public static Item NOTE_STATION;
	public static Item NOTE_LAB;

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

		SANATORIUM_KEY = registerItem("sanatorium_key", props -> new VaultKeyItem(props.stacksTo(4), "Sanatorium Key"));
		CATACOMBS_KEY = registerItem("catacombs_key", props -> new VaultKeyItem(props.stacksTo(4), "Catacombs Key"));
		CLOCKTOWER_KEY = registerItem("clocktower_key", props -> new VaultKeyItem(props.stacksTo(4), "Clocktower Key"));
		RELAY_FUSE = registerItem("relay_fuse", props -> new RelayFuseItem(props.stacksTo(4)));
		FIELD_JOURNAL = registerItem("field_journal", props -> new FieldJournalItem(props.stacksTo(1)));
		DAWN_AMULET = registerItem("dawn_amulet", props -> new DawnAmuletItem(props.stacksTo(1)));

		BANDAGE = registerItem("bandage", props -> new BandageItem(props.stacksTo(16)));
		MEDKIT = registerItem("medkit", props -> new MedkitItem(props.stacksTo(4)));
		MILITARY_FLASHLIGHT_OFF = registerItem("military_flashlight_off", props -> new MilitaryFlashlightItem(props.durability(MILITARY_BATTERY), false));
		MILITARY_FLASHLIGHT_ON = registerItem("military_flashlight_on", props -> new MilitaryFlashlightItem(props.durability(MILITARY_BATTERY), true));
		MAGNESIUM_FLARE = registerItem("magnesium_flare", props -> new MagnesiumFlareItem(props.stacksTo(6), false));
		MAGNESIUM_FLARE_LIT = registerItem("magnesium_flare_lit", props -> new MagnesiumFlareItem(props.durability(MAGNESIUM_BURN_SECS), true));
		SOUND_LURE = registerItem("sound_lure", props -> new SoundLureItem(props.stacksTo(8)));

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
		NOTE_TOWER = registerItem("field_note_tower", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #18 — SIGNAL HILL FINAL PROTOCOL",
			"Four high-voltage Relay Fuses are needed to fire the Banishment Broadcast from this tower.",
			"They were locked inside Iron Vaults across the Sanatorium, Catacombs, Clocktower, and Ghost Town.",
			"Warning: activating the 4th fuse will summon THE ARCHITECT OF THE FOG directly to the tower.",
			"Power the Sanctuary Generator first, arm your Red Flares, and hold the line until Dawn breaks."));
		NOTE_ORPHANAGE = registerItem("field_note_orphanage", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #19 — WISH HOUSE ASH LEDGER",
			"The fire gutted the upper dormitory three winters ago, yet crying still echoes from the rafters.",
			"Deep wounds from the valley's anomalies will not stop bleeding on their own — wrap them with Bandages.",
			"Matron left a Field Medkit and sealed a Relay Vault behind the charred fireplace.",
			"Do not linger upstairs after dark without a Magnesium Flare."));
		NOTE_STATION = registerItem("field_note_station", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #20 — LAST TRAIN FROM TOLUCA",
			"Train 04 halted on Platform 2 when the fog swallowed the signal lights.",
			"We tossed Acoustic Sound Lures across the tracks to draw The Hollow away from the carriages.",
			"The conductor locked military-grade EMP-shielded Flashlights inside the rear cargo car.",
			"If you hear heavy iron boots on the gravel platform, kill your radio and hide inside Car 1."));
		NOTE_LAB = registerItem("field_note_lab", props -> new FieldNoteItem(props.stacksTo(1),
			"FIELD NOTE #21 — SUB-LEVEL B CONTAINMENT REPORT",
			"PROJECT NOCTURNE: Magnesium-white spectrum flares disrupt entity cohesion 3x faster than standard flares.",
			"Military Flashlights (Model MK-II) resisted every EMP surge generated by The Bell-Ringer and The Architect.",
			"Containment Cell 2 breached at 03:15. Crawlers are inside the ventilation shafts.",
			"Take the prototype gear from the lab vault and head straight for Signal Hill Transmission Tower."));
	}

	private static Item registerItem(String name, Function<Item.Properties, Item> factory) {
		Identifier id = Identifier.fromNamespaceAndPath(NocturneMod.MOD_ID, name);
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
		Item.Properties props = new Item.Properties().setId(key);
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props));
	}
}
