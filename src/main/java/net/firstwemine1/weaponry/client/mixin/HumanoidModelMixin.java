package net.firstwemine1.weaponry.client.mixin;

import net.firstwemine1.weaponry.client.pose.TwoHandedPose;
import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Third person: two-handed weapons are held with both arms (see {@link TwoHandedPose}). */
@Mixin(BipedModel.class)
abstract class HumanoidModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void weaponry$twoHandedPose(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, CallbackInfo ci) {
		TwoHandedPose.apply((BipedModel<?>) (Object) this, entity);
	}
}
