package pt.nocturne.core.mob;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public final class MobHorrorCommand {
	private MobHorrorCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("mobhorror")
				.then(Commands.literal("on")
					.executes(ctx -> {
						MobHorrorManager.setEnabled(true);
						ctx.getSource().sendSuccess(
							() -> Component.literal("[MobHorror] All-mob horror behavior ENABLED."),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("off")
					.executes(ctx -> {
						MobHorrorManager.setEnabled(false);
						ctx.getSource().sendSuccess(
							() -> Component.literal("[MobHorror] All-mob horror behavior DISABLED."),
							false
						);
						return 1;
					})
				)
				.then(Commands.literal("status")
					.executes(ctx -> {
						ctx.getSource().sendSuccess(
							() -> Component.literal(MobHorrorManager.getStatusSummary()),
							false
						);
						return 1;
					})
				)
			)
		);
	}
}
