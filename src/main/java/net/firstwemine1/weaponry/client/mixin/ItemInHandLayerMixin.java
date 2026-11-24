package net.firstwemine1.weaponry.client.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.util.math.vector.Quaternion;
import net.firstwemine1.weaponry.client.pose.TwoHandedPose;
import net.firstwemine1.weaponry.client.pose.TwoHandedPoseData;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.FirstPersonRenderer;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.entity.layers.HeldItemLayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.model.ItemCameraTransforms;
import net.minecraft.util.HandSide;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.firstwemine1.weaponry.parasol.Parasol;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Third person: a two-handed weapon in its pose is drawn along the line between both fists (see
 * {@link TwoHandedPose}) instead of sticking out of the main hand the vanilla way: vanilla's own offsets
 * after the hand are skipped, and the weapon is drawn with no display transform at the pose's spot.
 */
@Mixin(HeldItemLayer.class)
abstract class ItemInHandLayerMixin {
	/** The pose for the arm being drawn, or null to draw it the vanilla way. */
	@Unique
	private TwoHandedPoseData.Hold weaponry$hold;

	/**
	 * The open parasol (ParasolLayer) and the raised blowgun (BlowgunLayer) are drawn as 3D models, so the flat item
	 * isn't drawn in the hand.
	 */
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void weaponry$hideOpenParasol(LivingEntity entity, ItemStack stack, ItemCameraTransforms.TransformType context, HandSide arm,
			com.mojang.blaze3d.matrix.MatrixStack poseStack, IRenderTypeBuffer buffers, int light, CallbackInfo ci) {
		if (Parasol.openIn(entity, stack) || net.firstwemine1.weaponry.client.blowgun.BlowgunClient.raisedStack(entity, stack)) {
			ci.cancel();
		}
	}

	@Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/model/IHasArm;translateToHand(Lnet/minecraft/util/HandSide;Lcom/mojang/blaze3d/matrix/MatrixStack;)V",
			shift = At.Shift.AFTER))
	private void weaponry$checkPose(LivingEntity entity, ItemStack stack, ItemCameraTransforms.TransformType context, HandSide arm,
			MatrixStack poseStack, IRenderTypeBuffer buffers, int light, CallbackInfo ci) {
		EntityModel<?> model = ((LayerRenderer<?, ?>) (Object) this).getParentModel();
		weaponry$hold = arm == entity.getMainArm() ? TwoHandedPose.active(entity, model.attackTime) : null;
	}

	@Redirect(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/matrix/MatrixStack;mulPose(Lnet/minecraft/util/math/vector/Quaternion;)V"))
	private void weaponry$skipRotation(MatrixStack poseStack, Quaternion rotation) {
		if (weaponry$hold == null) {
			poseStack.mulPose(rotation);
		}
	}

	@Redirect(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/matrix/MatrixStack;translate(DDD)V"))
	private void weaponry$skipOffset(MatrixStack poseStack, double x, double y, double z) {
		if (weaponry$hold == null) {
			poseStack.translate(x, y, z);
		}
	}

	@Redirect(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/FirstPersonRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/model/ItemCameraTransforms$TransformType;ZLcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;I)V"))
	private void weaponry$placeWeapon(FirstPersonRenderer renderer, LivingEntity entity, ItemStack stack, ItemCameraTransforms.TransformType context,
			boolean leftHand, MatrixStack poseStack, IRenderTypeBuffer buffers, int light) {
		if (weaponry$hold == null) {
			renderer.renderItem(entity, stack, context, leftHand, poseStack, buffers, light);
			return;
		}
		TwoHandedPose.placeItem(poseStack, weaponry$hold);
		renderer.renderItem(entity, stack, ItemCameraTransforms.TransformType.NONE, false, poseStack, buffers, light);
	}
}
