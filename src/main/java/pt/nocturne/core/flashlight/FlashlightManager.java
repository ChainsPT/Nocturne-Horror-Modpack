package pt.nocturne.core.flashlight;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import pt.nocturne.core.registry.NocturneItems;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class FlashlightManager {
	private static final Map<UUID, Integer> blackoutTimers = new HashMap<>();
	private static final Map<UUID, Integer> failureCooldowns = new HashMap<>();
	private static int tickCounter = 0;

	private FlashlightManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(FlashlightManager::onServerTick);
	}

	private static void onServerTick(MinecraftServer server) {
		tickCounter++;
		boolean isOneSecondMark = (tickCounter % 20 == 0);

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			UUID id = player.getUUID();

			int cd = failureCooldowns.getOrDefault(id, 0);
			if (cd > 0) {
				failureCooldowns.put(id, cd - 1);
			}

			// 1. Handle flashlights currently in temporary electrical failure (DEAD)
			InteractionHand deadHand = findHandWithItem(player, NocturneItems.FLASHLIGHT_DEAD);
			if (deadHand != null) {
				int remaining = blackoutTimers.getOrDefault(id, 40) - 1;
				if (remaining <= 0) {
					ItemStack deadStack = player.getItemInHand(deadHand);
					ItemStack restored = new ItemStack(NocturneItems.FLASHLIGHT_ON);
					restored.setDamageValue(deadStack.getDamageValue());
					player.setItemInHand(deadHand, restored);
					blackoutTimers.remove(id);
					player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.7f, 1.45f);
					showBatteryBar(player, restored, "Restored");
				} else {
					blackoutTimers.put(id, remaining);
				}
				continue;
			} else {
				blackoutTimers.remove(id);
			}

			// 2. Handle active flashlight (battery drain + dynamic malfunctions every 1s)
			if (!isOneSecondMark) {
				continue;
			}

			InteractionHand onHand = findHandWithItem(player, NocturneItems.FLASHLIGHT_ON);
			if (onHand == null) {
				continue;
			}

			ItemStack stack = player.getItemInHand(onHand);
			int maxDamage = stack.getMaxDamage();
			int nextDamage = stack.getDamageValue() + (player.isCreative() ? 0 : 1);

			if (nextDamage >= maxDamage - 1) {
				ItemStack offStack = new ItemStack(NocturneItems.FLASHLIGHT_OFF);
				offStack.setDamageValue(maxDamage - 1);
				player.setItemInHand(onHand, offStack);
				player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.85f, 0.75f);
				player.sendSystemMessage(
					Component.literal("[Flashlight] Battery depleted!"),
					true
				);
				continue;
			}

			stack.setDamageValue(nextDamage);

			// Calculate dynamic electrical failure probability
			if (failureCooldowns.getOrDefault(id, 0) > 0) {
				continue;
			}

			float batteryRatio = 1.0f - ((float) nextDamage / (float) maxDamage);
			int lightLevel = player.level().getMaxLocalRawBrightness(player.blockPosition());

			AABB scanArea = player.getBoundingBox().inflate(14.0);
			boolean threatNearby = !player.level().getEntitiesOfClass(
				LivingEntity.class,
				scanArea,
				entity -> entity != player
					&& entity.isAlive()
					&& !entity.getType().getCategory().isFriendly()
			).isEmpty();

			float failureChance = 0.0f;
			if (batteryRatio <= 0.25f) {
				failureChance += 0.055f; // Low battery causes frequent power drops
			}
			if (threatNearby) {
				failureChance += 0.075f; // Electromagnetic interference from nearby hostiles
			}
			if (lightLevel <= 3) {
				failureChance += 0.008f; // Rare tension glitches in pitch darkness
			}

			if (failureChance > 0.0f && player.getRandom().nextFloat() < failureChance) {
				int durationTicks = 40 + player.getRandom().nextInt(45); // 2.0 to 4.2 seconds
				triggerFailure(player, onHand, durationTicks);
			}
		}
	}

	public static boolean triggerFailure(ServerPlayer player, InteractionHand hand, int durationTicks) {
		ItemStack stack = player.getItemInHand(hand);
		if (!stack.is(NocturneItems.FLASHLIGHT_ON)) {
			return false;
		}
		ItemStack dead = new ItemStack(NocturneItems.FLASHLIGHT_DEAD);
		dead.setDamageValue(stack.getDamageValue());
		player.setItemInHand(hand, dead);
		blackoutTimers.put(player.getUUID(), durationTicks);
		failureCooldowns.put(player.getUUID(), 240); // 12s minimum cooldown between failures

		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
			SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.85f, 0.65f);
		player.sendSystemMessage(
			Component.literal("[Flashlight] ELECTRICAL FAILURE! Right-click to smack it back on."),
			true
		);
		return true;
	}

	public static void clearFailure(ServerPlayer player) {
		blackoutTimers.remove(player.getUUID());
		failureCooldowns.put(player.getUUID(), 160); // 8s stability window after smack
	}

	public static InteractionHand findHandWithItem(ServerPlayer player, Item item) {
		if (player.getMainHandItem().is(item)) {
			return InteractionHand.MAIN_HAND;
		}
		if (player.getOffhandItem().is(item)) {
			return InteractionHand.OFF_HAND;
		}
		return null;
	}

	public static void showBatteryBar(ServerPlayer player, ItemStack stack, String status) {
		int max = stack.getMaxDamage();
		int pct = Math.max(0, Math.round((1.0f - (float) stack.getDamageValue() / (float) max) * 100.0f));
		player.sendSystemMessage(
			Component.literal("[Flashlight] " + status + " | Battery: " + pct + "%"),
			true
		);
	}
}
