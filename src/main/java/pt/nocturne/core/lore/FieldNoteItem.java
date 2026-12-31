package pt.nocturne.core.lore;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import pt.nocturne.core.campaign.CampaignManager;
import pt.nocturne.core.registry.NocturneSounds;

public class FieldNoteItem extends Item {
	private final String title;
	private final String[] lines;

	public FieldNoteItem(Properties properties, String title, String... lines) {
		super(properties);
		this.title = title;
		this.lines = lines;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			level.playSound(
				null, player.getX(), player.getY(), player.getZ(),
				NocturneSounds.PAPER_RUSTLE, SoundSource.PLAYERS,
				0.85f, 0.95f + level.getRandom().nextFloat() * 0.12f
			);

			int count = CampaignManager.recordNoteRead(serverPlayer.getUUID(), this.title);

			serverPlayer.sendSystemMessage(Component.literal("┌──────────────────────────────────────────────┐"), false);
			serverPlayer.sendSystemMessage(Component.literal("  " + this.title), false);
			serverPlayer.sendSystemMessage(Component.literal("├──────────────────────────────────────────────┤"), false);
			for (String line : this.lines) {
				serverPlayer.sendSystemMessage(Component.literal("  " + line), false);
			}
			serverPlayer.sendSystemMessage(Component.literal("└────────── [Journal: " + count + "/" + CampaignManager.TOTAL_NOTES + " Archived] ──────────┘"), false);
		}
		return InteractionResult.SUCCESS;
	}
}
