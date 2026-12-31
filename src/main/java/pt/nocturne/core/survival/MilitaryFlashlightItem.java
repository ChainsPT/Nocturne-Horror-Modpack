package pt.nocturne.core.survival;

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

public class MilitaryFlashlightItem extends Item {
	private final boolean lit;

	public MilitaryFlashlightItem(Properties properties, boolean lit) {
		super(properties);
		this.lit = lit;
	}

	public boolean isLit() {
		return this.lit;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			// Sneak + Right-Click reloads using an Industrial Battery from inventory!
			if (sp.isShiftKeyDown()) {
				if (stack.getDamageValue() <= 0) {
					sp.sendSystemMessage(Component.literal("[Military Flashlight] Battery cell is already at 100%."), true);
					return InteractionResult.SUCCESS;
				}
				if (consumeBattery(sp) || sp.isCreative()) {
					stack.setDamageValue(0);
					level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.8f, 1.35f);
					sp.sendSystemMessage(Component.literal("[Military Flashlight] High-capacity cell recharged to 100% (EMP Shielded)."), true);
				} else {
					sp.sendSystemMessage(Component.literal("[Military Flashlight] Need an Industrial Battery in inventory to recharge."), true);
				}
				return InteractionResult.SUCCESS;
			}

			// Normal Right-Click toggles ON / OFF (never fails from EMP!)
			if (!this.lit && stack.getDamageValue() >= stack.getMaxDamage() - 1) {
				sp.sendSystemMessage(Component.literal("[Military Flashlight] Battery depleted! Sneak + Right-Click with a Battery to recharge."), true);
				return InteractionResult.SUCCESS;
			}

			Item nextItem = this.lit ? NocturneItems.MILITARY_FLASHLIGHT_OFF : NocturneItems.MILITARY_FLASHLIGHT_ON;
			ItemStack swapped = new ItemStack(nextItem);
			swapped.setDamageValue(stack.getDamageValue());
			sp.setItemInHand(hand, swapped);
			level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.65f, this.lit ? 0.85f : 1.15f);
		}
		return InteractionResult.SUCCESS;
	}

	private static boolean consumeBattery(ServerPlayer sp) {
		var inv = sp.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(NocturneItems.BATTERY)) {
				s.shrink(1);
				return true;
			}
		}
		return false;
	}
}
