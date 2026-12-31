package pt.nocturne.core.bestiary;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import pt.nocturne.core.flashlight.FlashlightManager;
import pt.nocturne.core.registry.NocturneItems;
import pt.nocturne.core.registry.NocturneSounds;
import pt.nocturne.core.survival.SanctuaryManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CrawlerManager {
	public static final String CRAWLER_NAME = "The Crawler";
	private static final Map<UUID, UUID> activeByPlayer = new HashMap<>();
	private static final Map<UUID, Integer> cooldownByPlayer = new HashMap<>();
	private static int tickCounter = 0;

	private CrawlerManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(CrawlerManager::onServerTick);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) continue;
			UUID pid = player.getUUID();
			int cd = cooldownByPlayer.getOrDefault(pid, 1400);
			if (cd > 0) cooldownByPlayer.put(pid, cd - 1);

			UUID cid = activeByPlayer.get(pid);
			if (cid != null) {
				Entity e = level.getEntity(cid);
				if (!(e instanceof Mob crawler) || !crawler.isAlive()) {
					activeByPlayer.remove(pid);
					cooldownByPlayer.put(pid, 2000 + level.getRandom().nextInt(1500));
					continue;
				}
				tickCrawler(level, player, crawler);
			} else if (cd <= 0 && tickCounter % 80 == 0) {
				int skyLight = level.getBrightness(LightLayer.SKY, player.blockPosition());
				boolean undergroundOrIndoors = player.blockPosition().getY() < 58 || skyLight <= 3;
				if (undergroundOrIndoors && !player.isCreative() && !player.isSpectator()
					&& !SanctuaryManager.isPosInSanctuary(player.blockPosition())
					&& level.getRandom().nextFloat() < 0.25f) {
					spawnCrawlerNearPlayer(level, player);
				}
			}
		}
	}

	public static Mob spawnCrawlerNearPlayer(ServerLevel level, ServerPlayer player) {
		clearPlayerCrawler(level, player);
		BlockPos spot = findDarkSpotNear(level, player);
		if (spot == null) spot = MimicManager.findSpawnSpot(level, player, true, 9.0, 15.0);
		if (spot == null) return null;

		Mob crawler = MimicManager.createById(level, "cave_spider", "spider");
		if (crawler == null) return null;

		crawler.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
		crawler.setPersistenceRequired();
		crawler.setCustomName(Component.literal(CRAWLER_NAME));
		crawler.setCustomNameVisible(false);
		level.addFreshEntity(crawler);

		level.sendParticles(ParticleTypes.SMOKE, crawler.getX(), crawler.getY() + 0.5, crawler.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
		level.playSound(null, crawler.getX(), crawler.getY() + 0.6, crawler.getZ(), NocturneSounds.HOLLOW_BREATH, SoundSource.HOSTILE, 0.48f, 1.38f);

		activeByPlayer.put(player.getUUID(), crawler.getUUID());
		return crawler;
	}

	public static void clearPlayerCrawler(ServerLevel level, ServerPlayer player) {
		UUID cid = activeByPlayer.remove(player.getUUID());
		if (cid != null) {
			Entity e = level.getEntity(cid);
			if (e != null) e.discard();
		}
	}

	public static String getStatus(ServerLevel level, ServerPlayer player) {
		UUID cid = activeByPlayer.get(player.getUUID());
		if (cid == null) return "[Crawler] No active Crawler nearby.";
		Entity e = level.getEntity(cid);
		if (e == null) return "[Crawler] Inactive.";
		int d = (int) Math.round(Math.sqrt(e.distanceToSqr(player)));
		return "[Crawler] Stalking | Distance: " + d + "m";
	}

	private static void tickCrawler(ServerLevel level, ServerPlayer player, Mob crawler) {
		double dist = Math.sqrt(crawler.distanceToSqr(player));
		if (dist > 38.0) {
			crawler.discard();
			activeByPlayer.remove(player.getUUID());
			return;
		}

		boolean holdingFlare = FlashlightManager.findHandWithItem(player, NocturneItems.FLARE_LIT) != null;
		boolean nearFlare = !level.getEntitiesOfClass(
			ItemEntity.class, crawler.getBoundingBox().inflate(7.0),
			i -> i.isAlive() && i.getItem().is(NocturneItems.FLARE_LIT)
		).isEmpty();

		if (nearFlare || (holdingFlare && dist < 7.0)) {
			Vec3 away = crawler.position().subtract(player.position());
			away = new Vec3(away.x, 0.0, away.z);
			if (away.lengthSqr() > 0.01) {
				away = away.normalize();
				crawler.getNavigation().moveTo(crawler.getX() + away.x * 8.0, crawler.getY(), crawler.getZ() + away.z * 8.0, 1.45);
			}
			return;
		}

		if (!player.isCreative() && !player.isSpectator() && tickCounter % 8 == 0) {
			crawler.setTarget(player);
			crawler.getNavigation().moveTo(player.getX(), player.getY(), player.getZ(), 1.35);
		}
	}

	private static BlockPos findDarkSpotNear(ServerLevel level, ServerPlayer player) {
		var rand = level.getRandom();
		BlockPos center = player.blockPosition();
		for (int i = 0; i < 16; i++) {
			int dx = rand.nextInt(19) - 9;
			int dz = rand.nextInt(19) - 9;
			if (dx * dx + dz * dz < 36) continue;
			for (int dy = -2; dy <= 2; dy++) {
				BlockPos p = center.offset(dx, dy, dz);
				if (!level.getBlockState(p.below()).isAir()
					&& level.getFluidState(p.below()).isEmpty()
					&& level.getBlockState(p).isAir()
					&& level.getBlockState(p.above()).isAir()) {
					return p;
				}
			}
		}
		return null;
	}
}
