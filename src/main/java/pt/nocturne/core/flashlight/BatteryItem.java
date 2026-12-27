package pt.nocturne.core.flashlight;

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

public class BatteryItem extends Item {
	public BatteryItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		InteractionHand otherHand = (hand == InteractionHand.MAIN_HAND)
			? InteractionHand.OFF_HAND
			: InteractionHand.MAIN_HAND;
		ItemStack otherStack = player.getItemInHand(otherHand);

		if (!(otherStack.getItem() instanceof FlashlightItem)) {
			if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendSystemMessage(
					Component.literal("[Battery] Hold the Flashlight in your other hand to recharge."),
					true
				);
			}
			return InteractionResult.PASS;
		}

		if (otherStack.getDamageValue() <= 0) {
			if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendSystemMessage(
					Component.literal("[Flashlight] Battery is already at 100%."),
					true
				);
			}
			return InteractionResult.PASS;
		}

		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			otherStack.setDamageValue(0);
			if (!player.isCreative()) {
				player.getItemInHand(hand).shrink(1);
			}
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.65f, 1.3f);
			serverPlayer.sendSystemMessage(
				Component.literal("[Flashlight] Battery recharged to 100%!"),
				true
			);
		}

		return InteractionResult.SUCCESS;
	}
}
