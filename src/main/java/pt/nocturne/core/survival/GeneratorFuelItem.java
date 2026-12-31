package pt.nocturne.core.survival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public class GeneratorFuelItem extends Item {
	public GeneratorFuelItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
			BlockPos foundGen = findNearbyGenerator(serverLevel, serverPlayer.blockPosition());
			if (foundGen == null) {
				serverPlayer.sendSystemMessage(
					Component.literal("[Generator] Stand within 5 blocks of a Diesel Generator (Blast Furnace in ruins/megastructures) to refuel it."),
					true
				);
				return InteractionResult.SUCCESS;
			}

			SanctuaryManager.activateSanctuary(serverLevel, foundGen, serverPlayer);
			if (!serverPlayer.isCreative()) {
				stack.shrink(1);
			}
		}
		return InteractionResult.SUCCESS;
	}

	private static BlockPos findNearbyGenerator(ServerLevel level, BlockPos center) {
		for (int dx = -5; dx <= 5; dx++) {
			for (int dy = -3; dy <= 3; dy++) {
				for (int dz = -5; dz <= 5; dz++) {
					BlockPos p = center.offset(dx, dy, dz);
					if (level.getBlockState(p).is(Blocks.BLAST_FURNACE)) {
						return p;
					}
				}
			}
		}
		return null;
	}
}
