package pt.nocturne.core.structure;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class StructureCommand {
	private StructureCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("structure")
				.then(Commands.literal("spawn")
					.then(Commands.literal("lighthouse")
						.executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.LIGHTHOUSE))
					)
					.then(Commands.literal("chapel")
						.executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.CHAPEL))
					)
					.then(Commands.literal("bunker")
						.executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.BUNKER))
					)
				)
				.then(Commands.literal("list")
					.executes(ctx -> {
						List<StructureManager.PlacedRuin> ruins = StructureManager.getPlacedRuins();
						if (ruins.isEmpty()) {
							ctx.getSource().sendSuccess(
								() -> Component.literal("[Nocturne] No ruins generated yet. Explore farther out or run /structure spawn <lighthouse|chapel|bunker>."),
								false
							);
							return 1;
						}
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Nocturne] Discovered Ruins (" + ruins.size() + "):"),
							false
						);
						for (StructureManager.PlacedRuin ruin : ruins) {
							BlockPos p = ruin.origin();
							ctx.getSource().sendSuccess(
								() -> Component.literal(" - " + ruin.type().displayName + " at (" + p.getX() + ", " + p.getY() + ", " + p.getZ() + ")"),
								false
							);
						}
						return 1;
					})
				)
			)
		);
	}

	private static int spawn(net.minecraft.commands.CommandSourceStack source, StructureManager.RuinType type) {
		ServerPlayer player;
		try {
			player = source.getPlayerOrException();
		} catch (Exception e) {
			return 0;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return 0;
		}
		BlockPos pos = StructureManager.spawnRuinAhead(level, player, type);
		source.sendSuccess(
			() -> Component.literal("[Nocturne] Generated " + type.displayName + " ahead at (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")."),
			false
		);
		return 1;
	}
}
