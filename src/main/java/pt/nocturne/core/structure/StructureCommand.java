package pt.nocturne.core.structure;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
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
					.then(Commands.literal("lighthouse").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.LIGHTHOUSE)))
					.then(Commands.literal("chapel").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.CHAPEL)))
					.then(Commands.literal("bunker").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.BUNKER)))
					.then(Commands.literal("sanatorium").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.SANATORIUM)))
					.then(Commands.literal("manor").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.MANOR)))
					.then(Commands.literal("cemetery").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.CEMETERY)))
					.then(Commands.literal("cabin").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.CABIN)))
					.then(Commands.literal("dock").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.DOCK)))
					.then(Commands.literal("mine").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.MINE)))
					.then(Commands.literal("checkpoint").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.CHECKPOINT)))
					.then(Commands.literal("ritual").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.RITUAL)))
					.then(Commands.literal("ghosttown").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.GHOSTTOWN)))
					.then(Commands.literal("catacombs").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.CATACOMBS)))
					.then(Commands.literal("clocktower").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.CLOCKTOWER)))
					.then(Commands.literal("convoy").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.CONVOY)))
					.then(Commands.literal("tower").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.TOWER)))
					.then(Commands.literal("orphanage").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.ORPHANAGE)))
					.then(Commands.literal("station").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.STATION)))
					.then(Commands.literal("lab").executes(ctx -> spawn(ctx.getSource(), StructureManager.RuinType.LAB)))
				)
				.then(Commands.literal("list")
					.executes(ctx -> {
						List<StructureManager.PlacedRuin> ruins = StructureManager.getPlacedRuins();
						if (ruins.isEmpty()) {
							ctx.getSource().sendSuccess(
								() -> Component.literal("[Nocturne] No ruins generated yet. Run /structure spawn <ghosttown|catacombs|clocktower|convoy|sanatorium|manor|cemetery|dock|mine|checkpoint|ritual|lighthouse|chapel|bunker|cabin>."),
								false
							);
							return 1;
						}
						ctx.getSource().sendSuccess(
							() -> Component.literal("[Nocturne] Discovered Sites (" + ruins.size() + "):"),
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

	private static int spawn(CommandSourceStack source, StructureManager.RuinType type) {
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
