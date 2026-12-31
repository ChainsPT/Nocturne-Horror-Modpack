package pt.nocturne.core.campaign;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.event.NocturneSharedState;
import pt.nocturne.core.registry.NocturneSounds;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class DawnAmuletItem extends Item {
	private static final Map<UUID, Long> lastPulseMs = new HashMap<>();

	public DawnAmuletItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
			long now = System.currentTimeMillis();
			long prev = lastPulseMs.getOrDefault(sp.getUUID(), 0L);
			if (now - prev < 45_000L && !sp.isCreative()) {
				long waitSec = (45_000L - (now - prev)) / 1000L + 1;
				sp.sendSystemMessage(Component.literal("[Dawn Amulet] Recharging radiant ward (" + waitSec + "s remaining)."), true);
				return InteractionResult.SUCCESS;
			}

			lastPulseMs.put(sp.getUUID(), now);
			NocturneSharedState.triggerCalmingPulse();
			sp.setHealth(Math.min(sp.getMaxHealth(), sp.getHealth() + 6.0f));

			sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(), NocturneSounds.TOWER_POWERUP, SoundSource.PLAYERS, 0.85f, 1.35f);
			sl.sendParticles(ParticleTypes.FLAME, sp.getX(), sp.getY() + 1.0, sp.getZ(), 36, 2.2, 1.0, 2.2, 0.05);

			List<Mob> nearby = sl.getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(18.0), m -> m.isAlive() && !m.getType().getCategory().isFriendly());
			for (Mob mob : nearby) {
				Vec3 away = mob.position().subtract(sp.position());
				away = new Vec3(away.x, 0.0, away.z);
				if (away.lengthSqr() > 0.01) {
					away = away.normalize();
					mob.setTarget(null);
					mob.getNavigation().moveTo(mob.getX() + away.x * 12.0, mob.getY(), mob.getZ() + away.z * 12.0, 1.45);
				}
			}
			sp.sendSystemMessage(Component.literal("[Dawn Amulet] A golden pulse drives back the shadows and steadies your heart!"), true);
		}
		return InteractionResult.SUCCESS;
	}
}
