package net.firstwemine1.weaponry.client.mixin;

import net.firstwemine1.weaponry.client.parasol.ParasolClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The mouse wheel, instead of changing the hotbar slot: with the parasol's canopy up it tilts the parasol; with the
 * blowgun raised it loads the next dart type.
 */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void weaponry$parasolTilt(long window, double xOffset, double yOffset, CallbackInfo ci) {
		if (window == minecraft.getWindow().handle() && minecraft.gui.screen() == null && minecraft.player != null
				&& !minecraft.player.isSpectator() && (ParasolClient.scroll(yOffset)
				|| net.firstwemine1.weaponry.client.blowgun.BlowgunClient.scroll(yOffset))) {
			ci.cancel();
		}
	}
}
