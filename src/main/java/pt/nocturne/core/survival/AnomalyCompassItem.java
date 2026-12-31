package pt.nocturne.core.survival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.structure.StructureManager;

import java.util.List;

public class AnomalyCompassItem extends Item {
	public AnomalyCompassItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			List<StructureManager.PlacedRuin> ruins = StructureManager.getPlacedRuins();
			level.playSound(
				null, player.getX(), player.getY(), player.getZ(),
				NocturneSounds.RADIO_STATIC_LOW, SoundSource.PLAYERS,
				0.42f, 1.35f
			);

			if (ruins.isEmpty()) {
				serverPlayer.sendSystemMessage(
					Component.literal("[Compass] Needle spins wildly — explore further into the fog to detect nearby ruins."),
					true
				);
				return InteractionResult.SUCCESS;
			}

			BlockPos pPos = serverPlayer.blockPosition();
			StructureManager.PlacedRuin nearest = null;
			double bestDistSq = Double.MAX_VALUE;
			for (StructureManager.PlacedRuin ruin : ruins) {
				double dSq = pPos.distSqr(ruin.origin());
				if (dSq < bestDistSq) {
					bestDistSq = dSq;
					nearest = ruin;
				}
			}

			if (nearest != null) {
				int dist = (int) Math.round(Math.sqrt(bestDistSq));
				String dir = getCardinal(pPos, nearest.origin());
				BlockPos o = nearest.origin();
				serverPlayer.sendSystemMessage(
					Component.literal("[Compass] Nearest site: " + nearest.type().displayName + " (" + dist + "m " + dir + " | " + o.getX() + ", " + o.getZ() + ")"),
					true
				);
			}
		}
		return InteractionResult.SUCCESS;
	}

	private static String getCardinal(BlockPos from, BlockPos to) {
		int dx = to.getX() - from.getX();
		int dz = to.getZ() - from.getZ();
		double angle = Math.toDegrees(Math.atan2(dz, dx));
		if (angle < 0) angle += 360.0;
		if (angle < 22.5 || angle >= 337.5) return "East";
		if (angle < 67.5) return "South-East";
		if (angle < 112.5) return "South";
		if (angle < 157.5) return "South-West";
		if (angle < 202.5) return "West";
		if (angle < 247.5) return "North-West";
		if (angle < 292.5) return "North";
		return "North-East";
	}
}
