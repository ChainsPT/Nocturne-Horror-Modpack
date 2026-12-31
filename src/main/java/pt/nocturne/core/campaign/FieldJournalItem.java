package pt.nocturne.core.campaign;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import pt.nocturne.core.client.NocturneClientUi;
import pt.nocturne.core.registry.NocturneSounds;

public class FieldJournalItem extends Item {
	public FieldJournalItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			boolean opened = NocturneClientUi.openFieldJournalScreen(player.getUUID());
			if (!opened) {
				player.displayClientMessage(Component.literal(CampaignManager.getCampaignSummary(player.getUUID())), false);
			}
			return InteractionResult.SUCCESS;
		}

		if (player instanceof ServerPlayer sp) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), NocturneSounds.PAPER_RUSTLE, SoundSource.PLAYERS, 0.85f, 0.94f);
			sp.sendSystemMessage(Component.literal(CampaignManager.getCampaignSummary(sp.getUUID())), true);
		}
		return InteractionResult.SUCCESS;
	}
}
