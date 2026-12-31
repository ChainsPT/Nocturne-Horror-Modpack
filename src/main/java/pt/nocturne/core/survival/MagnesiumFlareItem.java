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
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;

public class MagnesiumFlareItem extends Item {
	private final boolean lit;

	public MagnesiumFlareItem(Properties properties, boolean lit) {
		super(properties);
		this.lit = lit;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (this.lit) {
			return InteractionResult.PASS;
		}
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			ItemStack litStack = new ItemStack(NocturneItems.MAGNESIUM_FLARE_LIT);
			if (!sp.isCreative()) {
				stack.shrink(1);
			}
			if (stack.isEmpty()) {
				sp.setItemInHand(hand, litStack);
			} else {
				sp.addItem(litStack);
			}

			level.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(), NocturneSounds.MAGNESIUM_IGNITE, SoundSource.PLAYERS, 0.90f, 1.0f);
			if (level instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sp.getX(), sp.getY() + 1.2, sp.getZ(), 22, 0.45, 0.45, 0.45, 0.04);
			}
			sp.sendSystemMessage(Component.literal("[Magnesium Flare] Blinding white-cyan flare ignited! Drop (Q) to stun bosses and burn shadows!"), true);
		}
		return InteractionResult.SUCCESS;
	}
}
