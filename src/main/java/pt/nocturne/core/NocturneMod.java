package pt.nocturne.core;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pt.nocturne.core.bestiary.BellRingerManager;
import pt.nocturne.core.bestiary.BestiaryCommand;
import pt.nocturne.core.bestiary.CrawlerManager;
import pt.nocturne.core.bestiary.MimicManager;
import pt.nocturne.core.bestiary.ShadeManager;
import pt.nocturne.core.campaign.CampaignCommand;
import pt.nocturne.core.campaign.FinalBossManager;
import pt.nocturne.core.event.EventCommand;
import pt.nocturne.core.event.OtherworldEventManager;
import pt.nocturne.core.flare.FlareManager;
import pt.nocturne.core.flashlight.FlashlightCommand;
import pt.nocturne.core.flashlight.FlashlightManager;
import pt.nocturne.core.hollow.HollowCommand;
import pt.nocturne.core.hollow.HollowManager;
import pt.nocturne.core.mob.MobHorrorCommand;
import pt.nocturne.core.mob.MobHorrorManager;
import pt.nocturne.core.radio.PocketRadioManager;
import pt.nocturne.core.registry.NocturneCreativeTab;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.structure.StructureCommand;
import pt.nocturne.core.structure.StructureManager;
import pt.nocturne.core.survival.SanctuaryCommand;
import pt.nocturne.core.survival.SanctuaryManager;
import pt.nocturne.core.survival.StarterKitManager;
import pt.nocturne.core.survival.BleedingManager;
import pt.nocturne.core.survival.TacticalHudManager;
import pt.nocturne.core.survival.Tier2GearManager;
import pt.nocturne.core.watcher.WatcherCommand;
import pt.nocturne.core.watcher.WatcherManager;
import pt.nocturne.core.weather.WeatherHorrorManager;
import pt.nocturne.core.worldgen.WorldGenCommand;
import pt.nocturne.core.worldgen.WorldGenHorrorManager;

public class NocturneMod implements ModInitializer {
	public static final String MOD_ID = "nocturnecore";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		NocturneSounds.register();
		NocturneItems.register();
		NocturneCreativeTab.register();
		FlashlightManager.register();
		PocketRadioManager.register();
		FlareManager.register();
		WeatherHorrorManager.register();

		// Psychological Bestiary + Final Boss
		WatcherManager.register();
		HollowManager.register();
		MimicManager.register();
		ShadeManager.register();
		CrawlerManager.register();
		BellRingerManager.register();
		FinalBossManager.register();
		MobHorrorManager.register();

		// World Gen, 16 Structures, Sanctuaries, Tactical HUD & Dynamic Events
		WorldGenHorrorManager.register();
		StructureManager.register();
		SanctuaryManager.register();
		TacticalHudManager.register();
		BleedingManager.register();
		Tier2GearManager.register();
		OtherworldEventManager.register();
		StarterKitManager.register();

		// Commands
		FlashlightCommand.register();
		WatcherCommand.register();
		HollowCommand.register();
		BestiaryCommand.register();
		MobHorrorCommand.register();
		WorldGenCommand.register();
		StructureCommand.register();
		SanctuaryCommand.register();
		EventCommand.register();
		CampaignCommand.register();

		LOGGER.info("[Nocturne Core] v3.3 'Complete Edition' Initialized: Vault Keys, 4 Relay Fuses, Transmission Tower, Final Boss, Field Journal, Tactical HUD & 12 Advancements.");
	}
}
