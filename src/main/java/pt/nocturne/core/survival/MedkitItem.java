package pt.nocturne.core.survival;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import pt.nocturne.core.event.NocturneSharedState;
import pt.nocturne.core.registry.NocturneSounds;

public class MedkitItem extends Item {
	public MedkitItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			BleedingManager.stopBleeding(sp);
			NocturneSharedState.triggerCalmingPulse();
			sp.setHealth(Math.min(sp.getMaxHealth(), sp.getHealth() + 10.0f));
			level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), NocturneSounds.BANDAGE_WRAP, SoundSource.PLAYERS, 0.95f, 0.88f);
			if (level instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sp.getX(), sp.getY() + 1.0, sp.getZ(), 12, 0.4, 0.5, 0.4, 0.02);
			}
			sp.sendSystemMessage(Component.literal("[Medkit] Trauma treated (+10 HP), bleeding stopped, and nerves steadied."), true);
			if (!sp.isCreative()) stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
