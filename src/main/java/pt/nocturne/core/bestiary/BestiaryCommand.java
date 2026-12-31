package pt.nocturne.core.bestiary;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class BestiaryCommand {
	private BestiaryCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			// /mimic
			dispatcher.register(Commands.literal("mimic")
				.then(Commands.literal("spawn").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					var m = MimicManager.spawnMimicNearPlayer(lvl, p, true);
					ctx.getSource().sendSuccess(() -> Component.literal(m != null ? "[Mimic] A pale Lost Survivor appeared ahead in the fog..." : "[Mimic] No safe spot found."), false);
					return 1;
				}))
				.then(Commands.literal("reveal").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					boolean ok = MimicManager.forceReveal(lvl, p);
					ctx.getSource().sendSuccess(() -> Component.literal(ok ? "[Mimic] Forced true form reveal!" : "[Mimic] No disguised Mimic active."), false);
					return 1;
				}))
				.then(Commands.literal("status").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					ctx.getSource().sendSuccess(() -> Component.literal(MimicManager.getStatus(lvl, p)), false);
					return 1;
				}))
				.then(Commands.literal("clear").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					MimicManager.clearPlayerMimic(lvl, p);
					ctx.getSource().sendSuccess(() -> Component.literal("[Mimic] Cleared."), false);
					return 1;
				}))
			);

			// /shade
			dispatcher.register(Commands.literal("shade")
				.then(Commands.literal("spawn").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					var m = ShadeManager.spawnShadeNearPlayer(lvl, p, true);
					ctx.getSource().sendSuccess(() -> Component.literal(m != null ? "[Shade] The Shade emerged from the shadows." : "[Shade] No safe spot found."), false);
					return 1;
				}))
				.then(Commands.literal("status").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					ctx.getSource().sendSuccess(() -> Component.literal(ShadeManager.getStatus(lvl, p)), false);
					return 1;
				}))
				.then(Commands.literal("clear").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					ShadeManager.clearPlayerShade(lvl, p);
					ctx.getSource().sendSuccess(() -> Component.literal("[Shade] Cleared."), false);
					return 1;
				}))
			);

			// /crawler
			dispatcher.register(Commands.literal("crawler")
				.then(Commands.literal("spawn").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					var m = CrawlerManager.spawnCrawlerNearPlayer(lvl, p);
					ctx.getSource().sendSuccess(() -> Component.literal(m != null ? "[Crawler] The Crawler skitters nearby..." : "[Crawler] No safe spot found."), false);
					return 1;
				}))
				.then(Commands.literal("status").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					ctx.getSource().sendSuccess(() -> Component.literal(CrawlerManager.getStatus(lvl, p)), false);
					return 1;
				}))
				.then(Commands.literal("clear").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					CrawlerManager.clearPlayerCrawler(lvl, p);
					ctx.getSource().sendSuccess(() -> Component.literal("[Crawler] Cleared."), false);
					return 1;
				}))
			);

			// /bellringer
			dispatcher.register(Commands.literal("bellringer")
				.then(Commands.literal("spawn").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					var m = BellRingerManager.spawnBossNearPlayer(lvl, p, true);
					ctx.getSource().sendSuccess(() -> Component.literal(m != null ? "[Bell-Ringer] Mini-Boss spawned ahead in the mist!" : "[Bell-Ringer] No safe spot found."), false);
					return 1;
				}))
				.then(Commands.literal("toll").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					BellRingerManager.forceToll(lvl, p);
					return 1;
				}))
				.then(Commands.literal("status").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					ctx.getSource().sendSuccess(() -> Component.literal(BellRingerManager.getStatus(lvl, p)), false);
					return 1;
				}))
				.then(Commands.literal("clear").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					BellRingerManager.clearPlayerBoss(lvl, p);
					ctx.getSource().sendSuccess(() -> Component.literal("[Bell-Ringer] Cleared."), false);
					return 1;
				}))
			);
		});
	}
}
