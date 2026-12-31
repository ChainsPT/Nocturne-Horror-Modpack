package pt.nocturne.core.worldgen;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class WorldGenCommand {
	private WorldGenCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("worldgen")
				.then(Commands.literal("status")
					.executes(ctx -> {
						ctx.getSource().sendSuccess(() -> Component.literal(WorldGenHorrorManager.getStatusText()), false);
						return 1;
					})
				)
				.then(Commands.literal("on")
					.executes(ctx -> {
						WorldGenHorrorManager.setEnabled(true);
						ctx.getSource().sendSuccess(() -> Component.literal("[WorldGen] Dark world corruption ENABLED."), false);
						return 1;
					})
				)
				.then(Commands.literal("off")
					.executes(ctx -> {
						WorldGenHorrorManager.setEnabled(false);
						ctx.getSource().sendSuccess(() -> Component.literal("[WorldGen] Dark world corruption DISABLED."), false);
						return 1;
					})
				)
				.then(Commands.literal("corrupt")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						if (!(player.level() instanceof ServerLevel level)) return 0;
						int chunks = WorldGenHorrorManager.corruptAroundPlayerNow(level, player);
						ctx.getSource().sendSuccess(
							() -> Component.literal("[WorldGen] Blighted " + chunks + " chunks around your position."),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("landmark")
					.then(Commands.literal("lamp").executes(ctx -> spawnLm(ctx.getSource(), WorldGenHorrorManager.LandmarkType.LAMP)))
					.then(Commands.literal("grave").executes(ctx -> spawnLm(ctx.getSource(), WorldGenHorrorManager.LandmarkType.GRAVE)))
					.then(Commands.literal("well").executes(ctx -> spawnLm(ctx.getSource(), WorldGenHorrorManager.LandmarkType.WELL)))
					.then(Commands.literal("barricade").executes(ctx -> spawnLm(ctx.getSource(), WorldGenHorrorManager.LandmarkType.BARRICADE)))
					.then(Commands.literal("deadtree").executes(ctx -> spawnLm(ctx.getSource(), WorldGenHorrorManager.LandmarkType.DEADTREE)))
				)
			)
		);
	}

	private static int spawnLm(CommandSourceStack source, WorldGenHorrorManager.LandmarkType type) {
		ServerPlayer player;
		try {
			player = source.getPlayerOrException();
		} catch (Exception e) {
			return 0;
		}
		if (!(player.level() instanceof ServerLevel level)) return 0;
		BlockPos pos = WorldGenHorrorManager.spawnLandmarkAhead(level, player, type);
		source.sendSuccess(
			() -> Component.literal("[WorldGen] Placed " + type.displayName + " at (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")."),
			false
		);
		return 1;
	}
}
