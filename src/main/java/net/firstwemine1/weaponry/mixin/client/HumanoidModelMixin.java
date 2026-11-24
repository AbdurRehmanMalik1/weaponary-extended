package net.firstwemine1.weaponry.mixin.client;

import net.firstwemine1.weaponry.client.blowgun.BlowgunClient;
import net.firstwemine1.weaponry.client.parasol.ParasolPose;
import net.firstwemine1.weaponry.client.pose.TwoHandedPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Third person: two-handed weapons are held with both arms (see {@link TwoHandedPose}), and the open parasol
 * poses the whole player (see {@link ParasolPose}). The parasol moves parts vanilla never moves back (body and
 * head positions), and one model draws every player, so each frame starts from the default pose.
 */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
	@org.spongepowered.asm.mixin.Unique
	private float[][] weaponry$defaultPose;

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
	private void weaponry$resetPose(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, CallbackInfo ci) {
		HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
		net.minecraft.client.model.geom.ModelPart[] parts = {model.head, model.hat, model.body, model.rightArm, model.leftArm,
				model.rightLeg, model.leftLeg};
		// 1.18.2 parts don't remember their default pose, so it is stored on the first frame (before anything moved them).
		if (weaponry$defaultPose == null) {
			weaponry$defaultPose = new float[parts.length][];
			for (int i = 0; i < parts.length; i++) {
				net.minecraft.client.model.geom.ModelPart p = parts[i];
				weaponry$defaultPose[i] = new float[] {p.x, p.y, p.z, p.xRot, p.yRot, p.zRot};
			}
		}
		for (int i = 0; i < parts.length; i++) {
			float[] pose = weaponry$defaultPose[i];
			parts[i].setPos(pose[0], pose[1], pose[2]);
			parts[i].xRot = pose[3];
			parts[i].yRot = pose[4];
			parts[i].zRot = pose[5];
		}
	}

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void weaponry$twoHandedPose(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, CallbackInfo ci) {
		TwoHandedPose.apply((HumanoidModel<?>) (Object) this, entity);
		ParasolPose.apply((HumanoidModel<?>) (Object) this, entity, ageInTicks);
		BlowgunClient.pose((HumanoidModel<?>) (Object) this, entity);
	}
}
