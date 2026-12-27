package pt.nocturne.core.flare;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.registry.NocturneItems;

public class FlareItem extends Item {
	private final boolean lit;

	public FlareItem(Properties properties, boolean lit) {
		super(properties);
		this.lit = lit;
	}

	public boolean isLit() {
		return this.lit;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);

		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			if (!this.lit) {
				// Ignite an unlit emergency flare
				ItemStack litFlare = new ItemStack(NocturneItems.FLARE_LIT);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 0.85f, 1.15f);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, 0.65f, 1.35f);

				if (player.isShiftKeyDown()) {
					// Sneak + Right-Click: strike and immediately throw forward!
					if (!player.isCreative()) {
						stack.shrink(1);
					}
					throwLitFlare(level, serverPlayer, litFlare);
					serverPlayer.sendSystemMessage(
						Component.literal("[Flare] Ignited and thrown!"),
						true
					);
				} else if (stack.getCount() == 1 && !player.isCreative()) {
					player.setItemInHand(hand, litFlare);
					serverPlayer.sendSystemMessage(
						Component.literal("[Flare] Ignited! Right-click again to throw it forward."),
						true
					);
				} else {
					if (!player.isCreative()) {
						stack.shrink(1);
					}
					if (!player.addItem(litFlare)) {
						throwLitFlare(level, serverPlayer, litFlare);
					} else {
						serverPlayer.sendSystemMessage(
							Component.literal("[Flare] Ignited! Hold it or Right-Click to throw."),
							true
						);
					}
				}
			} else {
				// Already lit: Right-Click throws the burning flare forward into the fog!
				ItemStack thrown = stack.copy();
				player.setItemInHand(hand, ItemStack.EMPTY);
				throwLitFlare(level, serverPlayer, thrown);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, 0.50f, 1.55f);
				serverPlayer.sendSystemMessage(
					Component.literal("[Flare] Thrown into the dark!"),
					true
				);
			}
		}

		return InteractionResult.SUCCESS;
	}

	private static void throwLitFlare(Level level, ServerPlayer player, ItemStack litStack) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		ItemEntity entity = new ItemEntity(
			level,
			eye.x + look.x * 0.4,
			eye.y - 0.15,
			eye.z + look.z * 0.4,
			litStack
		);
		entity.setDeltaMovement(look.scale(0.85).add(0.0, 0.16, 0.0));
		entity.setPickUpDelay(35); // Prevents instantly catching your own thrown flare
		level.addFreshEntity(entity);
	}
}
