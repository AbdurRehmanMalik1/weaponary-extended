package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise;
import net.minecraft.entity.passive.horse.AbstractHorseEntity;
import net.minecraft.util.math.vector.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Horse Breaker: a ridden horse won't take off next to a cheval de frise. Its collision already stops a weak jump;
 * this stops a strong horse jumping clean over it. The rider's jump waits in {@code playerJumpPendingScale} until
 * {@code travel} runs it, on the side that moves the mount (the rider's client), which knows the blocks around it.
 */
@Mixin(AbstractHorseEntity.class)
abstract class AbstractHorseMixin {
	@Shadow
	protected float playerJumpPendingScale;

	@Inject(method = "travel", at = @At("HEAD"))
	private void weaponry$refuseJump(Vector3d travel, CallbackInfo ci) {
		if (playerJumpPendingScale > 0.0f && ChevalDeFrise.refusesJump((AbstractHorseEntity) (Object) this)) {
			playerJumpPendingScale = 0.0f;
		}
	}
}
