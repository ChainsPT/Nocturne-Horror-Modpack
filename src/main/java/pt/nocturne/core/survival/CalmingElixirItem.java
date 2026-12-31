package pt.nocturne.core.survival;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import pt.nocturne.core.registry.NocturneSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import pt.nocturne.core.event.NocturneSharedState;

public class CalmingElixirItem extends Item {
	public CalmingElixirItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			float newHealth = Math.min(serverPlayer.getMaxHealth(), serverPlayer.getHealth() + 5.0f);
			serverPlayer.setHealth(newHealth);
			NocturneSharedState.triggerCalmingPulse();

			level.playSound(
				null, player.getX(), player.getY(), player.getZ(),
				NocturneSounds.WATCHER_VANISH, SoundSource.PLAYERS,
				0.85f, 0.92f + level.getRandom().nextFloat() * 0.14f
			);
			if (level instanceof ServerLevel serverLevel) {
				serverLevel.sendParticles(
					ParticleTypes.SOUL_FIRE_FLAME,
					player.getX(), player.getY() + 1.1, player.getZ(),
					10, 0.35, 0.45, 0.35, 0.02
				);
			}
			serverPlayer.sendSystemMessage(
				Component.literal("[Nocturne] You drink the Calming Elixir. Your pulse slows and the whispers fade."),
				true
			);
			if (!serverPlayer.isCreative()) {
				stack.shrink(1);
			}
		}
		return InteractionResult.SUCCESS;
	}
}
