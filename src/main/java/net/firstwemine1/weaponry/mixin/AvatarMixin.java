package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.parasol.Parasol;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Under the parasol's canopy a player's hitbox is the ducked height for the tilt (see ParasolPlayerMixin). */
@Mixin(Avatar.class)
abstract class AvatarMixin {
	@Inject(method = "getDefaultDimensions", at = @At("HEAD"), cancellable = true)
	private void weaponry$canopyDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
		if ((Object) this instanceof Player player && Parasol.canopy(player)) {
			cir.setReturnValue(Parasol.canopyDimensions(player));
		}
	}
}
