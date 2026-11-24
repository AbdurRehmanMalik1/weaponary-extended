package net.firstwemine1.weaponry.parasol;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;

/**
 * The parasol's hitbox and Drift. Runs on both sides: the client moves its own player, the server checks it.
 * Under the canopy the hitbox shrinks to the ducked height for the tilt, and the body turns with the view; Drift caps
 * the fall and clears the fall distance, so landing under it does no damage. (On Fabric this is ParasolPlayerMixin.)
 */
final class ParasolPlayerEvents {
	/**
	 * The canopy height each player's hitbox was last sized for; no entry when the canopy isn't up. One map per side:
	 * entities compare by id, and in single player the client and server copies of a player share it.
	 */
	private static final Map<Player, Float> CLIENT_HEIGHT = new WeakHashMap<>();
	private static final Map<Player, Float> SERVER_HEIGHT = new WeakHashMap<>();

	private ParasolPlayerEvents() {
	}

	static void register() {
		MinecraftForge.EVENT_BUS.addListener(ParasolPlayerEvents::size);
		MinecraftForge.EVENT_BUS.addListener(ParasolPlayerEvents::tick);
	}

	private static void size(EntityEvent.Size event) {
		// Also fired from the entity constructor, before the held items exist.
		if (event.getEntity() instanceof Player player && player.getUseItem() != null && Parasol.canopy(player)) {
			event.setNewSize(Parasol.canopyDimensions(player));
			event.setNewEyeHeight(Parasol.canopyHeight(player) - 0.2f);
		}
	}

	private static void tick(TickEvent.PlayerTickEvent event) {
		Player player = event.player;
		if (event.phase == TickEvent.Phase.START) {
			// Before the player moves: Drift caps the fall.
			Vec3 motion = player.getDeltaMovement();
			if (motion.y < -Parasol.DRIFT_FALL && Parasol.drifting(player)) {
				player.setDeltaMovement(motion.x, -Parasol.DRIFT_FALL, motion.z);
			}
			return;
		}
		float height = Parasol.canopy(player) ? Parasol.canopyHeight(player) : -1;
		Map<Player, Float> heights = player.level().isClientSide() ? CLIENT_HEIGHT : SERVER_HEIGHT;
		Float last = heights.get(player);
		if (last == null ? height != -1 : last != height) {
			if (height == -1) {
				heights.remove(player);
			} else {
				heights.put(player, height);
			}
			player.refreshDimensions();
		}
		// The canopy is drawn (and checked) in the body's frame. Vanilla lets the body lag up to 50 degrees behind
		// where the player looks; with the parasol open the body turns with the view, so it covers where you look.
		if (Parasol.open(player)) {
			player.yBodyRot = player.getYRot();
		}
		// Both sides: the server works out fall damage from the client's moves, and doesn't track its velocity.
		if (Parasol.drifting(player)) {
			player.resetFallDistance();
		}
	}
}
