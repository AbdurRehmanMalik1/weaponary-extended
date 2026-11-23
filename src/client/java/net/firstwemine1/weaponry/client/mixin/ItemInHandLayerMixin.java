package net.firstwemine1.weaponry.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.firstwemine1.weaponry.client.pose.HeldStack;
import net.firstwemine1.weaponry.client.pose.TwoHandedPose;
import net.firstwemine1.weaponry.client.pose.TwoHandedPoseData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Quaternionf;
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
	/**
	 * The open parasol (ParasolLayer) and the raised blowgun (BlowgunLayer) are drawn as 3D models, so the flat item
	 * isn't drawn in the hand that holds them.
	 */
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void weaponry$hideOpenParasolAndBlowgun(ArmedEntityRenderState state, ItemStackRenderState item, HumanoidArm arm,
			PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		net.minecraft.client.player.AbstractClientPlayer player = net.firstwemine1.weaponry.client.RenderedPlayer.of(state);
		if (player == null || !player.isUsingItem()) {
			return;
		}
		HumanoidArm usedArm = player.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND ? player.getMainArm()
				: player.getMainArm().getOpposite();
		if (arm == usedArm && (net.firstwemine1.weaponry.parasol.Parasol.open(player)
				|| net.firstwemine1.weaponry.client.blowgun.BlowgunClient.raised(player))) {
			ci.cancel();
		}
	}

	@Unique
	private TwoHandedPoseData.Hold weaponry$hold;
	/** The weapon resolved with no display transform, so the pose alone places it. */
	@Unique
	private final ItemStackRenderState weaponry$plainItem = new ItemStackRenderState();

	@Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
			shift = At.Shift.AFTER))
	private void weaponry$checkPose(ArmedEntityRenderState state, ItemStackRenderState item, HumanoidArm arm, PoseStack poseStack,
			MultiBufferSource buffers, int light, CallbackInfo ci) {
		weaponry$hold = arm == state.mainArm ? TwoHandedPose.active(state) : null;
		if (weaponry$hold != null) {
			Minecraft minecraft = Minecraft.getInstance();
			minecraft.getItemModelResolver().updateForTopItem(weaponry$plainItem, ((HeldStack) state).weaponry$mainHandStack(),
					ItemDisplayContext.NONE, false, minecraft.level, null, 0);
		}
	}

	@WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V"))
	private void weaponry$skipRotation(PoseStack poseStack, Quaternionf rotation, Operation<Void> original) {
		if (weaponry$hold == null) {
			original.call(poseStack, rotation);
		}
	}

	@WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
	private void weaponry$skipOffset(PoseStack poseStack, float x, float y, float z, Operation<Void> original) {
		if (weaponry$hold == null) {
			original.call(poseStack, x, y, z);
		}
	}

	@WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V"))
	private void weaponry$placeWeapon(ItemStackRenderState item, PoseStack poseStack, MultiBufferSource buffers, int light,
			int overlay, Operation<Void> original) {
		if (weaponry$hold == null) {
			original.call(item, poseStack, buffers, light, overlay);
			return;
		}
		TwoHandedPose.placeItem(poseStack, weaponry$hold);
		original.call(weaponry$plainItem, poseStack, buffers, light, overlay);
	}
}
