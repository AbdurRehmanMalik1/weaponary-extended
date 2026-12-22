package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.phys.Vec3;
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
@Mixin(AbstractHorse.class)
abstract class AbstractHorseMixin {
	@Shadow
	protected float playerJumpPendingScale;

	@Inject(method = "travel", at = @At("HEAD"))
	private void weaponry$refuseJump(Vec3 travel, CallbackInfo ci) {
		if (playerJumpPendingScale > 0.0f && ChevalDeFrise.refusesJump((AbstractHorse) (Object) this)) {
			playerJumpPendingScale = 0.0f;
		}
	}
}
