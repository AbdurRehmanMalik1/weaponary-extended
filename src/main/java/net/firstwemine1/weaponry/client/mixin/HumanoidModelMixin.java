package net.firstwemine1.weaponry.client.mixin;

import net.firstwemine1.weaponry.client.pose.TwoHandedPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Third person: two-handed weapons are held with both arms (see {@link TwoHandedPose}). */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void weaponry$twoHandedPose(HumanoidRenderState state, CallbackInfo ci) {
		TwoHandedPose.apply((HumanoidModel<?>) (Object) this, state);
	}
}
