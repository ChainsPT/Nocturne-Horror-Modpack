package pt.nocturne.core.event;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class EventCommand {
	private EventCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("event")
				.then(Commands.literal("siren")
					.executes(ctx -> {
						OtherworldEventManager.startOtherworldSiren(ctx.getSource().getServer(), 150);
						return 1;
					})
				)
				.then(Commands.literal("bloodfog")
					.executes(ctx -> {
						OtherworldEventManager.startBloodFog(ctx.getSource().getServer(), 130);
						return 1;
					})
				)
				.then(Commands.literal("nightmare")
					.executes(ctx -> {
						ServerPlayer p = ctx.getSource().getPlayerOrException();
						if (!(p.level() instanceof ServerLevel lvl)) return 0;
						OtherworldEventManager.triggerNightmareAmbush(lvl, p);
						return 1;
					})
				)
				.then(Commands.literal("stop")
					.executes(ctx -> {
						OtherworldEventManager.stopCurrentEvent(ctx.getSource().getServer());
						return 1;
					})
				)
				.then(Commands.literal("status")
					.executes(ctx -> {
						ctx.getSource().sendSuccess(() -> Component.literal(OtherworldEventManager.getStatusText()), false);
						return 1;
					})
				)
			)
		);
	}
}
