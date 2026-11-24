package net.firstwemine1.weaponry.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Quaternion;
import net.firstwemine1.weaponry.client.pose.TwoHandedPose;
import net.firstwemine1.weaponry.parasol.Parasol;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Third person: a two-handed weapon in its pose is drawn along the line between both fists (see
 * {@link TwoHandedPose}) instead of sticking out of the main hand the vanilla way: vanilla's own offsets
 * after the hand are skipped, and the weapon is drawn with no display transform at the pose's spot.
 */
@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerMixin {
	/** The pose for the arm being drawn, or null to draw it the vanilla way. */
	@Unique
	private net.firstwemine1.weaponry.client.pose.TwoHandedPoseData.Hold weaponry$hold;

	/**
	 * The open parasol (ParasolLayer) and the raised blowgun (BlowgunLayer) are drawn as 3D models, so the flat item
	 * isn't drawn in the hand.
	 */
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void weaponry$hideOpenParasol(LivingEntity entity, ItemStack stack, ItemTransforms.TransformType context, HumanoidArm arm,
			PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (Parasol.openIn(entity, stack) || net.firstwemine1.weaponry.client.blowgun.BlowgunClient.raisedStack(entity, stack)) {
			ci.cancel();
		}
	}

	@Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
			shift = At.Shift.AFTER))
	private void weaponry$checkPose(LivingEntity entity, ItemStack stack, ItemTransforms.TransformType context, HumanoidArm arm,
			PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		EntityModel<?> model = ((RenderLayer<?, ?>) (Object) this).getParentModel();
		weaponry$hold = arm == entity.getMainArm() ? TwoHandedPose.active(entity, model.attackTime) : null;
	}

	@WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lcom/mojang/math/Quaternion;)V"))
	private void weaponry$skipRotation(PoseStack poseStack, Quaternion rotation, Operation<Void> original) {
		if (weaponry$hold == null) {
			original.call(poseStack, rotation);
		}
	}

	@WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V"))
	private void weaponry$skipOffset(PoseStack poseStack, double x, double y, double z, Operation<Void> original) {
		if (weaponry$hold == null) {
			original.call(poseStack, x, y, z);
		}
	}

	@WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/client/renderer/block/model/ItemTransforms$TransformType;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
	private void weaponry$placeWeapon(ItemInHandRenderer renderer, LivingEntity entity, ItemStack stack, ItemTransforms.TransformType context,
			boolean leftHand, PoseStack poseStack, MultiBufferSource buffers, int light, Operation<Void> original) {
		if (weaponry$hold == null) {
			original.call(renderer, entity, stack, context, leftHand, poseStack, buffers, light);
			return;
		}
		TwoHandedPose.placeItem(poseStack, weaponry$hold);
		original.call(renderer, entity, stack, ItemTransforms.TransformType.NONE, false, poseStack, buffers, light);
	}
}
