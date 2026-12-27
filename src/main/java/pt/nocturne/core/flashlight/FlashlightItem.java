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
import pt.nocturne.core.registry.NocturneItems;

public class FlashlightItem extends Item {
	public enum State {
		OFF,
		ON,
		DEAD
	}

	private final State state;

	public FlashlightItem(Properties properties, State state) {
		super(properties);
		this.state = state;
	}

	public State getState() {
		return this.state;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack current = player.getItemInHand(hand);

		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			int damage = current.getDamageValue();
			int maxDamage = current.getMaxDamage();

			if (this.state == State.OFF) {
				if (damage >= maxDamage - 1) {
					level.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.7f, 1.4f);
					serverPlayer.sendSystemMessage(
						Component.literal("[Flashlight] Out of battery! Hold a Battery in your other hand and right-click."),
						true
					);
					return InteractionResult.FAIL;
				}
				ItemStack turnedOn = new ItemStack(NocturneItems.FLASHLIGHT_ON);
				turnedOn.setDamageValue(damage);
				player.setItemInHand(hand, turnedOn);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.75f, 1.35f);
				FlashlightManager.showBatteryBar(serverPlayer, turnedOn, "ON");
			} else if (this.state == State.ON) {
				ItemStack turnedOff = new ItemStack(NocturneItems.FLASHLIGHT_OFF);
				turnedOff.setDamageValue(damage);
				player.setItemInHand(hand, turnedOff);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.75f, 0.9f);
				FlashlightManager.showBatteryBar(serverPlayer, turnedOff, "OFF");
			} else if (this.state == State.DEAD) {
				// Emergency smack mechanic to force the flashlight back on
				int newDamage = Math.min(maxDamage - 1, damage + 18); // costs ~3% battery
				ItemStack revived = new ItemStack(NocturneItems.FLASHLIGHT_ON);
				revived.setDamageValue(newDamage);
				player.setItemInHand(hand, revived);
				FlashlightManager.clearFailure(serverPlayer);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 0.85f, 0.8f);
				serverPlayer.sendSystemMessage(
					Component.literal("[Flashlight] Smack worked! Light restored."),
					true
				);
			}
		}

		return InteractionResult.SUCCESS;
	}
}
