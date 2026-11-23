package net.firstwemine1.weaponry.client.mixin;

import net.firstwemine1.weaponry.client.RenderedPlayer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Keeps the player on its render state (see {@link RenderedPlayer}). */
@Mixin(PlayerRenderState.class)
abstract class PlayerRenderStateMixin implements RenderedPlayer {
	@Unique
	@Nullable
	private AbstractClientPlayer weaponry$player;

	@Override
	@Nullable
	public AbstractClientPlayer weaponry$player() {
		return weaponry$player;
	}

	@Override
	public void weaponry$setPlayer(@Nullable AbstractClientPlayer player) {
		weaponry$player = player;
	}
}
