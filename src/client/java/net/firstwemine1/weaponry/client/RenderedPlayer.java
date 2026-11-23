package net.firstwemine1.weaponry.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Added to PlayerRenderState: the player it was taken from. Models and layers only get the render state, but the
 * parasol and blowgun poses need the player (what's in use, the drawn tilt). Set by PlayerRendererMixin.
 */
public interface RenderedPlayer {
	@Nullable
	AbstractClientPlayer weaponry$player();

	void weaponry$setPlayer(@Nullable AbstractClientPlayer player);

	/** The player behind a render state, or null if it isn't a player's. */
	@Nullable
	static AbstractClientPlayer of(Object state) {
		return state instanceof RenderedPlayer rendered ? rendered.weaponry$player() : null;
	}

	/** The fraction of a tick this frame is drawn at. */
	static float partialTick(EntityRenderState state) {
		return state.ageInTicks - Mth.floor(state.ageInTicks);
	}
}
