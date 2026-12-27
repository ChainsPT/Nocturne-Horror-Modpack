package pt.nocturne.core;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pt.nocturne.core.flare.FlareManager;
import pt.nocturne.core.flashlight.FlashlightCommand;
import pt.nocturne.core.flashlight.FlashlightManager;
import pt.nocturne.core.hollow.HollowCommand;
import pt.nocturne.core.hollow.HollowManager;
import pt.nocturne.core.mob.MobHorrorCommand;
import pt.nocturne.core.mob.MobHorrorManager;
import pt.nocturne.core.radio.PocketRadioManager;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.structure.StructureCommand;
import pt.nocturne.core.structure.StructureManager;
import pt.nocturne.core.survival.StarterKitManager;
import pt.nocturne.core.watcher.WatcherCommand;
import pt.nocturne.core.watcher.WatcherManager;
import pt.nocturne.core.weather.WeatherHorrorManager;

public class NocturneMod implements ModInitializer {
	public static final String MOD_ID = "nocturnecore";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		NocturneSounds.register();
		NocturneItems.register();
		FlashlightManager.register();
		PocketRadioManager.register();
		FlareManager.register();
		WeatherHorrorManager.register();
		WatcherManager.register();
		HollowManager.register();
		MobHorrorManager.register();
		StructureManager.register();
		StarterKitManager.register();

		FlashlightCommand.register();
		WatcherCommand.register();
		HollowCommand.register();
		MobHorrorCommand.register();
		StructureCommand.register();

		LOGGER.info("[Nocturne Core] v2.0 Initialized: All-Mob Horror Overhaul, 7 Procedural Ruins, Custom Audio & Psych Predators.");
	}
}
