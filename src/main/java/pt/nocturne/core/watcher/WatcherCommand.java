package pt.nocturne.core.watcher;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

public final class WatcherCommand {
	private WatcherCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("watcher")
				.then(Commands.literal("spawn")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						if (!(player.level() instanceof ServerLevel level)) {
							return 0;
						}
						Mob spawned = WatcherManager.spawnWatcherNearPlayer(level, player, true);
						if (spawned == null) {
							ctx.getSource().sendSuccess(
								() -> Component.literal("[Watcher] Could not find clear ground at the fog edge ahead."),
								false
							);
							return 0;
						}
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Watcher] Something has stepped into the fog ahead of you..."),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("ambush")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						if (!(player.level() instanceof ServerLevel level)) {
							return 0;
						}
						if (!WatcherManager.forceAmbush(level, player)) {
							ctx.getSource().sendSuccess(
								() -> Component.literal("[Watcher] No active Watcher nearby. Run /watcher spawn first."),
								false
							);
							return 0;
						}
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Watcher] Ambush triggered!"),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("clear")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						if (!(player.level() instanceof ServerLevel level)) {
							return 0;
						}
						int count = WatcherManager.clearPlayerWatcher(level, player);
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Watcher] Cleared " + count + " Watcher(s) from the fog."),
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
						String status = WatcherManager.getStatusText(level, player);
						ctx.getSource().sendSuccess(() -> Component.literal(status), false);
						return 1;
					})
				)
			)
		);
	}
}
