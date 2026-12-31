package pt.nocturne.core.campaign;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.survival.TacticalHudManager;

public final class CampaignCommand {
	private CampaignCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			// /campaign
			dispatcher.register(Commands.literal("campaign")
				.then(Commands.literal("status").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					ctx.getSource().sendSuccess(() -> Component.literal(CampaignManager.getCampaignSummary(p.getUUID())), false);
					return 1;
				}))
				.then(Commands.literal("keys").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					p.addItem(new ItemStack(NocturneItems.SANATORIUM_KEY));
					p.addItem(new ItemStack(NocturneItems.CATACOMBS_KEY));
					p.addItem(new ItemStack(NocturneItems.CLOCKTOWER_KEY));
					p.addItem(new ItemStack(NocturneItems.FIELD_JOURNAL));
					ctx.getSource().sendSuccess(() -> Component.literal("[Campaign] Granted all 3 Vault Keys & Field Journal."), false);
					return 1;
				}))
				.then(Commands.literal("fuses").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					p.addItem(new ItemStack(NocturneItems.RELAY_FUSE, 4));
					ctx.getSource().sendSuccess(() -> Component.literal("[Campaign] Granted 4x Transmission Relay Fuses."), false);
					return 1;
				}))
				.then(Commands.literal("reset").executes(ctx -> {
					CampaignManager.setInstalledFuses(0);
					ctx.getSource().sendSuccess(() -> Component.literal("[Campaign] Tower Relay Fuses reset to 0/4."), false);
					return 1;
				}))
			);

			// /boss
			dispatcher.register(Commands.literal("boss")
				.then(Commands.literal("spawn").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					var m = FinalBossManager.spawnFinalBoss(lvl, p, null);
					ctx.getSource().sendSuccess(() -> Component.literal(m != null ? "[Final Boss] THE ARCHITECT OF THE FOG has emerged!" : "[Final Boss] Spawn failed."), false);
					return 1;
				}))
				.then(Commands.literal("status").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					ctx.getSource().sendSuccess(() -> Component.literal(FinalBossManager.getStatusText(lvl)), false);
					return 1;
				}))
				.then(Commands.literal("clear").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					if (!(p.level() instanceof ServerLevel lvl)) return 0;
					FinalBossManager.clearBoss(lvl);
					ctx.getSource().sendSuccess(() -> Component.literal("[Final Boss] Cleared."), false);
					return 1;
				}))
			);

			// /hud
			dispatcher.register(Commands.literal("hud")
				.then(Commands.literal("on").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					TacticalHudManager.setHudEnabled(p.getUUID(), true);
					ctx.getSource().sendSuccess(() -> Component.literal("[HUD] Tactical Horror HUD ENABLED."), false);
					return 1;
				}))
				.then(Commands.literal("off").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					TacticalHudManager.setHudEnabled(p.getUUID(), false);
					ctx.getSource().sendSuccess(() -> Component.literal("[HUD] Tactical Horror HUD DISABLED."), false);
					return 1;
				}))
			);
		});
	}
}
