package pt.nocturne.core.survival;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import pt.nocturne.core.registry.NocturneSounds;

public class BandageItem extends Item {
	public BandageItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			boolean stoppedBleed = BleedingManager.stopBleeding(sp);
			float hp = sp.getHealth();
			if (!stoppedBleed && hp >= sp.getMaxHealth() - 0.1f) {
				sp.sendSystemMessage(Component.literal("[Bandage] You are not wounded or bleeding."), true);
				return InteractionResult.SUCCESS;
			}

			sp.setHealth(Math.min(sp.getMaxHealth(), hp + 3.0f));
			level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), NocturneSounds.BANDAGE_WRAP, SoundSource.PLAYERS, 0.85f, 0.96f);
			sp.sendSystemMessage(
				Component.literal(stoppedBleed ? "[Bandage] Bleeding stopped and wounds dressed (+3 HP)." : "[Bandage] Wounds dressed (+3 HP)."),
				true
			);
			if (!sp.isCreative()) stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
