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
	}

	private static SoundEvent registerSound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(NocturneMod.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
