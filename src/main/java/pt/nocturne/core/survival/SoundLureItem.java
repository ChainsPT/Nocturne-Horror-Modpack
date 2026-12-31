package pt.nocturne.core.survival;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class SoundLureItem extends Item {
	public SoundLureItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
			Vec3 look = sp.getLookAngle();
			Vec3 fwd = new Vec3(look.x, 0.0, look.z);
			if (fwd.lengthSqr() < 0.001) fwd = new Vec3(0.0, 0.0, 1.0);
			fwd = fwd.normalize();
			Vec3 targetPos = sp.position().add(fwd.scale(7.5));
			Tier2GearManager.deploySoundLure(sl, targetPos, sp);
			if (!sp.isCreative()) stack.shrink(1);
			sp.sendSystemMessage(Component.literal("[Sound Lure] Acoustic decoy deployed ahead — nearby predators are drawn to the ping!"), true);
		}
		return InteractionResult.SUCCESS;
	}
}
