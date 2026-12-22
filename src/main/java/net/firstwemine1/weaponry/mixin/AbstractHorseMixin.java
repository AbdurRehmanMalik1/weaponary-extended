package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Horse Breaker: a ridden horse (or camel) won't take off next to a cheval de frise. Its collision already stops a
 * weak jump; this stops a strong horse jumping clean over it. The jump runs on the side that moves the mount (the
 * rider's client), which knows the blocks around it.
 */
@Mixin({AbstractHorse.class, Camel.class})
abstract class AbstractHorseMixin {
	@Inject(method = "executeRidersJump", at = @At("HEAD"), cancellable = true)
	private void weaponry$refuseJump(float strength, Vec3 travel, CallbackInfo ci) {
		if (ChevalDeFrise.refusesJump((AbstractHorse) (Object) this)) {
			ci.cancel();
		}
	}
}
