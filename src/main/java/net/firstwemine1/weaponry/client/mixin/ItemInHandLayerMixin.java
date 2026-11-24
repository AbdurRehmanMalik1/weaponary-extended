package net.firstwemine1.weaponry.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.firstwemine1.weaponry.client.pose.TwoHandedPose;
import net.firstwemine1.weaponry.client.pose.TwoHandedPoseData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Third person: a two-handed weapon in its pose is drawn along the line between both fists (see
 * {@link TwoHandedPose}) instead of sticking out of the main hand the vanilla way.
 */
@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerMixin {
	/**
	 * The open parasol (ParasolLayer) and the raised blowgun (BlowgunLayer) are drawn as 3D models, so the flat item
	 * isn't drawn in the hand that holds them.
	 */
	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void weaponry$hideOpenParasolAndBlowgun(net.minecraft.client.renderer.entity.state.ArmedEntityRenderState state,
			net.minecraft.client.renderer.item.ItemStackRenderState item, net.minecraft.world.item.ItemStack stack,
			net.minecraft.world.entity.HumanoidArm arm, com.mojang.blaze3d.vertex.PoseStack poseStack,
			net.minecraft.client.renderer.SubmitNodeCollector collector, int light, CallbackInfo ci) {
		net.minecraft.client.player.AbstractClientPlayer player = net.firstwemine1.weaponry.client.RenderedPlayer.of(state);
		if (player != null && (net.firstwemine1.weaponry.parasol.Parasol.openIn(player, stack)
				|| net.firstwemine1.weaponry.client.blowgun.BlowgunClient.raisedStack(player, stack))) {
			ci.cancel();
		}
	}

	/** The hand's pose, saved right after translateToHand, before vanilla's own item offsets. */
	@Unique
	private PoseStack.Pose weaponry$hand;
	/** The weapon resolved with no display transform, so the pose alone places it. */
	@Unique
	private final ItemStackRenderState weaponry$plainItem = new ItemStackRenderState();

	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
			shift = At.Shift.AFTER))
	private void weaponry$saveHand(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm,
			PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		weaponry$hand = arm == state.mainArm ? poseStack.last().copy() : null;
	}

	@WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void weaponry$placeWeapon(ItemStackRenderState item, PoseStack poseStack, SubmitNodeCollector collector, int light,
			int overlay, int outline, Operation<Void> original, ArmedEntityRenderState state, ItemStackRenderState itemArg,
			ItemStack stack, HumanoidArm arm) {
		TwoHandedPoseData.Hold hold = weaponry$hand == null ? null : TwoHandedPose.active(state);
		if (hold == null) {
			original.call(item, poseStack, collector, light, overlay, outline);
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.getItemModelResolver().updateForTopItem(weaponry$plainItem, stack, ItemDisplayContext.NONE, minecraft.level, null, 0);
		poseStack.last().set(weaponry$hand);
		TwoHandedPose.placeItem(poseStack, hold);
		original.call(weaponry$plainItem, poseStack, collector, light, overlay, outline);
	}
}
