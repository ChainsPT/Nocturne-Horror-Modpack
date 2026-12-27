package pt.nocturne.core.radio;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;

public class PocketRadioItem extends Item {
	private final boolean active;

	public PocketRadioItem(Properties properties, boolean active) {
		super(properties);
		this.active = active;
	}

	public boolean isActive() {
		return this.active;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			if (this.active) {
				player.setItemInHand(hand, new ItemStack(NocturneItems.POCKET_RADIO_OFF));
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.45f, 0.75f);
				serverPlayer.sendSystemMessage(
					Component.literal("[Pocket Radio] Switched OFF (silent)."),
					true
				);
			} else {
				player.setItemInHand(hand, new ItemStack(NocturneItems.POCKET_RADIO_ON));
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.45f, 1.45f);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
					NocturneSounds.RADIO_STATIC_LOW, SoundSource.PLAYERS, 0.18f, 1.05f);
				serverPlayer.sendSystemMessage(
					Component.literal("[Pocket Radio] Switched ON — listening for hostile interference..."),
					true
				);
			}
		}
		return InteractionResult.SUCCESS;
	}
}
