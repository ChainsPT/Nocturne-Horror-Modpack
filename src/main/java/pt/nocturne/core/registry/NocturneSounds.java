package pt.nocturne.core.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import pt.nocturne.core.NocturneMod;

public final class NocturneSounds {
	public static SoundEvent RADIO_STATIC_LOW;
	public static SoundEvent RADIO_STATIC_HIGH;
	public static SoundEvent HEARTBEAT_THUMP;
	public static SoundEvent OTHERWORLD_DRONE;
	public static SoundEvent WATCHER_STARE;
	public static SoundEvent WATCHER_VANISH;
	public static SoundEvent HOLLOW_BREATH;
	public static SoundEvent HOLLOW_SHRIEK;
	public static SoundEvent HALLUCINATION_WHISPER;
	public static SoundEvent PAPER_RUSTLE;
	public static SoundEvent OTHERWORLD_SIREN;
	public static SoundEvent BELL_TOLL;
	public static SoundEvent MIMIC_LAUGH;
	public static SoundEvent GENERATOR_START;
	public static SoundEvent BOSS_ROAR;
	public static SoundEvent VAULT_UNLOCK;
	public static SoundEvent TOWER_POWERUP;
	public static SoundEvent BANDAGE_WRAP;
	public static SoundEvent DECOY_PING;
	public static SoundEvent MAGNESIUM_IGNITE;

	private NocturneSounds() {
	}

	public static void register() {
		RADIO_STATIC_LOW = registerSound("radio_static_low");
		RADIO_STATIC_HIGH = registerSound("radio_static_high");
		HEARTBEAT_THUMP = registerSound("heartbeat_thump");
		OTHERWORLD_DRONE = registerSound("otherworld_drone");
		WATCHER_STARE = registerSound("watcher_stare");
		WATCHER_VANISH = registerSound("watcher_vanish");
		HOLLOW_BREATH = registerSound("hollow_breath");
		HOLLOW_SHRIEK = registerSound("hollow_shriek");
		HALLUCINATION_WHISPER = registerSound("hallucination_whisper");
		PAPER_RUSTLE = registerSound("paper_rustle");
		OTHERWORLD_SIREN = registerSound("otherworld_siren");
		BELL_TOLL = registerSound("bell_toll");
		MIMIC_LAUGH = registerSound("mimic_laugh");
		GENERATOR_START = registerSound("generator_start");
		BOSS_ROAR = registerSound("boss_roar");
		VAULT_UNLOCK = registerSound("vault_unlock");
		TOWER_POWERUP = registerSound("tower_powerup");
		BANDAGE_WRAP = registerSound("bandage_wrap");
		DECOY_PING = registerSound("decoy_ping");
		MAGNESIUM_IGNITE = registerSound("magnesium_ignite");
	}

	private static SoundEvent registerSound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(NocturneMod.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
