package pt.nocturne.core.survival;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class SanctuaryCommand {
	private SanctuaryCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("sanctuary")
				.then(Commands.literal("place")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						if (!(player.level() instanceof ServerLevel level)) return 0;
						BlockPos target = player.blockPosition().relative(player.getDirection(), 2);
						SanctuaryManager.placeGeneratorAt(level, target);
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Sanctuary] Placed Diesel Generator ahead. Use Generator Fuel (Right-Click) to start it."),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("activate")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						if (!(player.level() instanceof ServerLevel level)) return 0;
						BlockPos target = player.blockPosition().relative(player.getDirection(), 2);
						SanctuaryManager.placeGeneratorAt(level, target);
						SanctuaryManager.activateSanctuary(level, target, player);
						return 1;
					})
				)
				.then(Commands.literal("status")
					.executes(ctx -> {
						ctx.getSource().sendSuccess(() -> Component.literal(SanctuaryManager.getStatusText()), false);
						return 1;
					})
				)
			)
		);
	}
}
