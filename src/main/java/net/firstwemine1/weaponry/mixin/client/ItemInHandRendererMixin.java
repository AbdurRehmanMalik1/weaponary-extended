package net.firstwemine1.weaponry.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.firstwemine1.weaponry.client.crossbow.CrossbowPose;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** First person: vanilla compares against {@code Items.CROSSBOW} for its hold and loading poses. */
@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
	@ModifyExpressionValue(method = {"renderHandsWithItems", "renderArmWithItem"},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;"))
	private Item weaponry$isCrossbow(Item item) {
		return CrossbowPose.asCrossbow(item);
	}

	@WrapOperation(method = {"renderHandsWithItems", "renderArmWithItem"},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/CrossbowItem;isCharged(Lnet/minecraft/world/item/ItemStack;)Z"))
	private boolean weaponry$isCharged(ItemStack stack, Operation<Boolean> original) {
		return CrossbowPose.isCharged(stack) || original.call(stack);
	}

	/** First person: the raised blowgun is a tube from under the view out to the crosshair, not an item in the hand. */
	@org.spongepowered.asm.mixin.injection.Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void weaponry$raisedBlowgun(net.minecraft.client.player.AbstractClientPlayer player, float partialTick, float pitch,
			net.minecraft.world.InteractionHand hand, float swingProgress, net.minecraft.world.item.ItemStack stack, float equippedProgress,
			com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (net.firstwemine1.weaponry.client.blowgun.BlowgunClient.raised(player) && player.getUsedItemHand() == hand) {
			net.firstwemine1.weaponry.client.blowgun.BlowgunClient.renderFirstPerson(poseStack, buffers, light);
			ci.cancel();
		}
	}
}
