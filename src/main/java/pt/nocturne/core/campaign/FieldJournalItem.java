package pt.nocturne.core.campaign;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.structure.StructureManager;

import java.util.Set;

public class FieldJournalItem extends Item {
	public FieldJournalItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), NocturneSounds.PAPER_RUSTLE, SoundSource.PLAYERS, 0.85f, 0.94f);
			Set<String> notes = CampaignManager.getDiscoveredNotes(sp.getUUID());

			sp.sendSystemMessage(Component.literal("╔══════════════════════════════════════════════╗"), false);
			sp.sendSystemMessage(Component.literal("║         NOCTURNE SURVIVOR FIELD JOURNAL      ║"), false);
			sp.sendSystemMessage(Component.literal("╠══════════════════════════════════════════════╣"), false);
			sp.sendSystemMessage(Component.literal("  " + CampaignManager.getCampaignSummary(sp.getUUID())), false);
			sp.sendSystemMessage(Component.literal("  Discovered Sites: " + StructureManager.getPlacedRuins().size()), false);
			sp.sendSystemMessage(Component.literal("  Objective: Find Keys -> Open Iron Vaults -> Collect 4 Relay Fuses"), false);
			sp.sendSystemMessage(Component.literal("             -> Power the Signal Hill Transmission Tower!"), false);
			sp.sendSystemMessage(Component.literal("╟──────────────────────────────────────────────╢"), false);
			if (notes.isEmpty()) {
				sp.sendSystemMessage(Component.literal("  [No Field Notes logged yet — Right-Click any Field Note to archive it.]"), false);
			} else {
				sp.sendSystemMessage(Component.literal("  Archived Field Notes (" + notes.size() + "/" + CampaignManager.TOTAL_NOTES + "):"), false);
				for (String title : notes) {
					sp.sendSystemMessage(Component.literal("   • " + title), false);
				}
			}
			sp.sendSystemMessage(Component.literal("╚══════════════════════════════════════════════╝"), false);
		}
		return InteractionResult.SUCCESS;
	}
}
