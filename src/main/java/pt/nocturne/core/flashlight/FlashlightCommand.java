package pt.nocturne.core.flashlight;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.survival.BleedingManager;

public final class FlashlightCommand {
	private static final int[] BATTERY_PRESETS = {0, 5, 15, 25, 50, 100};

	private FlashlightCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			LiteralArgumentBuilder<CommandSourceStack> batteryBranch = Commands.literal("battery");
			for (int pct : BATTERY_PRESETS) {
				batteryBranch.then(Commands.literal(String.valueOf(pct))
					.executes(ctx -> setBattery(ctx.getSource(), pct))
				);
			}

			dispatcher.register(Commands.literal("flashlight")
				.then(Commands.literal("give")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						player.addItem(new ItemStack(NocturneItems.FLASHLIGHT_OFF));
						player.addItem(new ItemStack(NocturneItems.BATTERY, 4));
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Nocturne] Given 1x Tactical Flashlight and 4x Industrial Batteries."),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("kit")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						player.addItem(new ItemStack(NocturneItems.FLASHLIGHT_OFF));
						player.addItem(new ItemStack(NocturneItems.BATTERY, 4));
						player.addItem(new ItemStack(NocturneItems.POCKET_RADIO_ON));
						player.addItem(new ItemStack(NocturneItems.FLARE, 6));
						player.addItem(new ItemStack(NocturneItems.CALMING_ELIXIR, 2));
						player.addItem(new ItemStack(NocturneItems.ANOMALY_COMPASS));
						player.addItem(new ItemStack(NocturneItems.GENERATOR_FUEL, 2));
						player.addItem(new ItemStack(NocturneItems.FIELD_JOURNAL));
						player.addItem(new ItemStack(NocturneItems.NOTE_ARRIVAL));
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Nocturne] Full v3.0 Survival Kit granted: Flashlight, Batteries, Radio, Flares, Calming Elixir, Anomaly Compass, Generator Fuel & Note #01."),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("notes")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						player.addItem(new ItemStack(NocturneItems.FIELD_JOURNAL));
						player.addItem(new ItemStack(NocturneItems.NOTE_ARRIVAL));
						player.addItem(new ItemStack(NocturneItems.NOTE_LIGHTHOUSE));
						player.addItem(new ItemStack(NocturneItems.NOTE_CHAPEL));
						player.addItem(new ItemStack(NocturneItems.NOTE_HOLLOW));
						player.addItem(new ItemStack(NocturneItems.NOTE_RADIO));
						player.addItem(new ItemStack(NocturneItems.NOTE_SANATORIUM));
						player.addItem(new ItemStack(NocturneItems.NOTE_MANOR));
						player.addItem(new ItemStack(NocturneItems.NOTE_CRYPT));
						player.addItem(new ItemStack(NocturneItems.NOTE_CABIN));
						player.addItem(new ItemStack(NocturneItems.NOTE_DOCK));
						player.addItem(new ItemStack(NocturneItems.NOTE_MINE));
						player.addItem(new ItemStack(NocturneItems.NOTE_CHECKPOINT));
						player.addItem(new ItemStack(NocturneItems.NOTE_RITUAL));
						player.addItem(new ItemStack(NocturneItems.NOTE_GHOSTTOWN));
						player.addItem(new ItemStack(NocturneItems.NOTE_CATACOMBS));
						player.addItem(new ItemStack(NocturneItems.NOTE_CLOCKTOWER));
						player.addItem(new ItemStack(NocturneItems.NOTE_CONVOY));
						player.addItem(new ItemStack(NocturneItems.NOTE_TOWER));
						player.addItem(new ItemStack(NocturneItems.NOTE_ORPHANAGE));
						player.addItem(new ItemStack(NocturneItems.NOTE_STATION));
						player.addItem(new ItemStack(NocturneItems.NOTE_LAB));
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Nocturne] Given all 21 Field Notes. Right-click any note to read."),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("fail")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						InteractionHand hand = FlashlightManager.findHandWithItem(player, NocturneItems.FLASHLIGHT_ON);
						if (hand == null) {
							ctx.getSource().sendSuccess(
								() -> Component.literal("[Nocturne] Hold the flashlight turned ON in either hand to test a failure."),
								false
							);
							return 0;
						}
						FlashlightManager.triggerFailure(player, hand, 70);
						return 1;
					})
				)
				.then(Commands.literal("tier2")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						player.addItem(new ItemStack(NocturneItems.MILITARY_FLASHLIGHT_OFF));
						player.addItem(new ItemStack(NocturneItems.MAGNESIUM_FLARE, 4));
						player.addItem(new ItemStack(NocturneItems.SOUND_LURE, 4));
						player.addItem(new ItemStack(NocturneItems.BANDAGE, 4));
						player.addItem(new ItemStack(NocturneItems.MEDKIT, 2));
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Nocturne] Tier 2 Tactical Kit granted: Military Flashlight (EMP-Shielded), 4x Magnesium Flares, 4x Sound Lures, 4x Bandages & 2x Medkits."),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("bleed")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						BleedingManager.inflictBleeding(player, 400);
						return 1;
					})
				)
				.then(batteryBranch)
			);
		});
	}

	private static int setBattery(CommandSourceStack source, int pct) {
		ServerPlayer player;
		try {
			player = source.getPlayerOrException();
		} catch (Exception e) {
			return 0;
		}

		ItemStack stack = player.getMainHandItem();
		if (!(stack.getItem() instanceof FlashlightItem)) {
			stack = player.getOffhandItem();
		}
		if (!(stack.getItem() instanceof FlashlightItem)) {
			source.sendSuccess(() -> Component.literal("[Nocturne] Hold the flashlight in either hand first."), false);
			return 0;
		}

		int max = stack.getMaxDamage();
		int damage = Math.clamp(Math.round((1.0f - pct / 100.0f) * max), 0, max - 1);
		stack.setDamageValue(damage);
		source.sendSuccess(() -> Component.literal("[Nocturne] Flashlight battery set to " + pct + "%."), false);
		return 1;
	}
}
