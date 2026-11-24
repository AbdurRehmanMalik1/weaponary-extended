package net.firstwemine1.weaponry.test;

import java.lang.reflect.Field;

import net.minecraft.server.level.ServerPlayer;

/** Test players. */
final class TestPlayers {
	private TestPlayers() {
	}

	/**
	 * A player who just joined can't be hurt for 3 seconds; these tests need hurting to count. Turns that off where the
	 * version keeps it in a {@code spawnInvulnerableTime} field (searched up the class tree); elsewhere does nothing.
	 */
	static void noSpawnProtection(ServerPlayer player) {
		// From 1.21.4 a player can't be hurt until its client has loaded, which a test player never reports.
		try {
			ServerPlayer.class.getMethod("setClientLoaded", boolean.class).invoke(player, true);
		} catch (NoSuchMethodException e) {
			// older versions: no such wait, or it moved to the connection (below)
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		for (Class<?> type = player.connection.getClass(); type != null; type = type.getSuperclass()) {
			try {
				java.lang.reflect.Method mark = type.getDeclaredMethod("markClientLoaded");
				mark.setAccessible(true);
				mark.invoke(player.connection);
				break;
			} catch (NoSuchMethodException e) {
				// keep looking up the tree
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
		for (Class<?> type = player.getClass(); type != null; type = type.getSuperclass()) {
			try {
				Field field = type.getDeclaredField("spawnInvulnerableTime");
				field.setAccessible(true);
				field.setInt(player, 0);
				return;
			} catch (NoSuchFieldException e) {
				// keep looking up the tree
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}
	}
}
