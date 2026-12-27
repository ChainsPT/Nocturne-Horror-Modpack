package pt.nocturne.core.client;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

public final class NocturneCommand {
	private NocturneCommand() {
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> literal(String name) {
		return LiteralArgumentBuilder.literal(name);
	}

	private static <T> RequiredArgumentBuilder<FabricClientCommandSource, T> argument(String name, ArgumentType<T> type) {
		return RequiredArgumentBuilder.argument(name, type);
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
			dispatcher.register(literal("nocturne")
				.then(literal("panic")
					.then(argument("level", FloatArgumentType.floatArg(0.0f, 1.0f))
						.executes(ctx -> {
							float level = FloatArgumentType.getFloat(ctx, "level");
							TensionEngine.setDebugOverride(level);
							ctx.getSource().sendFeedback(
								Component.literal("[Nocturne] Panic locked at " + Math.round(level * 100.0f) + "%")
							);
							return 1;
						})
					)
				)
				.then(literal("audio")
					.then(argument("volume", FloatArgumentType.floatArg(0.0f, 1.0f))
						.executes(ctx -> {
							float vol = FloatArgumentType.getFloat(ctx, "volume");
							TensionEngine.setAudioGain(vol);
							ctx.getSource().sendFeedback(
								Component.literal("[Nocturne] Sanity audio volume set to " + Math.round(vol * 100.0f) + "%")
							);
							return 1;
						})
					)
				)
				.then(literal("status")
					.executes(ctx -> {
						int pct = Math.round(TensionEngine.getEffectiveTension() * 100.0f);
						int aud = Math.round(TensionEngine.getAudioGain() * 100.0f);
						ctx.getSource().sendFeedback(
							Component.literal("[Nocturne] Tension: " + pct + "% | Sanity Audio: " + aud + "%")
						);
						return 1;
					})
				)
				.then(literal("reset")
					.executes(ctx -> {
						TensionEngine.clearDebugOverride();
						ctx.getSource().sendFeedback(
							Component.literal("[Nocturne] Automatic mode restored.")
						);
						return 1;
					})
				)
			)
		);
	}
}
