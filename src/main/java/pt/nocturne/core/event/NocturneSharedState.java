package pt.nocturne.core.event;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class NocturneSharedState {
	private static volatile boolean otherworldActive = false;
	private static volatile boolean bloodFogActive = false;
	private static volatile int calmingPulseCounter = 0;
	private static final Set<UUID> playersInSanctuary = new HashSet<>();

	private NocturneSharedState() {
	}

	public static boolean isOtherworldActive() {
		return otherworldActive;
	}

	public static void setOtherworldActive(boolean active) {
		otherworldActive = active;
	}

	public static boolean isBloodFogActive() {
		return bloodFogActive;
	}

	public static void setBloodFogActive(boolean active) {
		bloodFogActive = active;
	}

	public static void triggerCalmingPulse() {
		calmingPulseCounter++;
	}

	public static int getCalmingPulseCounter() {
		return calmingPulseCounter;
	}

	public static synchronized void setPlayerInSanctuary(UUID playerId, boolean safe) {
		if (safe) {
			playersInSanctuary.add(playerId);
		} else {
			playersInSanctuary.remove(playerId);
		}
	}

	public static synchronized boolean isPlayerInSanctuary(UUID playerId) {
		return playersInSanctuary.contains(playerId);
	}
}
