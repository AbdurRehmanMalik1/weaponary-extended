package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.parasol.Parasol;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The parasol's hitbox and Drift. Runs on both sides: the client moves its own player, the server checks it.
 * Under the canopy the hitbox shrinks to the ducked height for the tilt, and the body turns with the view; Drift caps the fall and clears the
 * fall distance, so landing under it does no damage.
 */
@Mixin(Player.class)
abstract class ParasolPlayerMixin {
	/** The canopy height the hitbox was last sized for, or -1 when the canopy isn't up. */
	@Unique
	private float weaponry$canopyHeight = -1;

	@Inject(method = "getDimensions", at = @At("HEAD"), cancellable = true)
	private void weaponry$canopyDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
		Player self = (Player) (Object) this;
		// Also called from the entity constructor, before the held items exist.
		if (self.getUseItem() != null && Parasol.canopy(self)) {
			cir.setReturnValue(Parasol.canopyDimensions(self));
		}
	}

	/** Eyes just under the canopy (1.20.1 keeps eye height apart from the dimensions). */
	@Inject(method = "getStandingEyeHeight", at = @At("HEAD"), cancellable = true)
	private void weaponry$canopyEyeHeight(Pose pose, EntityDimensions dimensions, CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		if (self.getUseItem() != null && Parasol.canopy(self)) {
			cir.setReturnValue(Parasol.canopyHeight(self) - 0.2f);
		}
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void weaponry$parasolTick(CallbackInfo ci) {
		Player self = (Player) (Object) this;
		float height = Parasol.canopy(self) ? Parasol.canopyHeight(self) : -1;
		if (height != weaponry$canopyHeight) {
			weaponry$canopyHeight = height;
			self.refreshDimensions();
		}
		// The canopy is drawn (and checked) in the body's frame. Vanilla lets the body lag up to 50 degrees behind
		// where the player looks; with the parasol open the body turns with the view, so it covers where you look.
		if (Parasol.open(self)) {
			self.yBodyRot = self.getYRot();
		}
		// Both sides: the server works out fall damage from the client's moves, and doesn't track its velocity.
		if (Parasol.drifting(self)) {
			self.resetFallDistance();
		}
	}

	@Inject(method = "travel", at = @At("HEAD"))
	private void weaponry$drift(Vec3 input, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		Vec3 motion = self.getDeltaMovement();
		if (motion.y < -Parasol.DRIFT_FALL && Parasol.drifting(self)) {
			self.setDeltaMovement(motion.x, -Parasol.DRIFT_FALL, motion.z);
		}
	}
}
