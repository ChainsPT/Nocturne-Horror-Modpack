package pt.nocturne.core.hollow;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

public final class HollowCommand {
	private HollowCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("hollow")
				.then(Commands.literal("spawn")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						if (!(player.level() instanceof ServerLevel level)) {
							return 0;
						}
						Mob spawned = HollowManager.spawnHollowNearPlayer(level, player, true);
						if (spawned == null) {
							ctx.getSource().sendSuccess(
								() -> Component.literal("[Hollow] Could not find clear ground ahead."),
								false
							);
							return 0;
						}
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Hollow] Something blind is breathing in the shadows ahead... Stay quiet or shine a light."),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("frenzy")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						if (!(player.level() instanceof ServerLevel level)) {
							return 0;
						}
						if (!HollowManager.forceFrenzy(level, player)) {
							ctx.getSource().sendSuccess(
								() -> Component.literal("[Hollow] No active Hollow nearby. Run /hollow spawn first."),
								false
							);
							return 0;
						}
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Hollow] Frenzy triggered! Shine bright light or drop a Red Flare!"),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("status")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						if (!(player.level() instanceof ServerLevel level)) {
							return 0;
						}
						String status = HollowManager.getStatusText(level, player);
						ctx.getSource().sendSuccess(() -> Component.literal(status), false);
						return 1;
					})
				)
				.then(Commands.literal("clear")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						if (!(player.level() instanceof ServerLevel level)) {
							return 0;
						}
						int removed = HollowManager.clearPlayerHollow(level, player);
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Hollow] Cleared " + removed + " Hollow(s)."),
							false
						);
						return 1;
					})
				)
			)
		);
	}
}
