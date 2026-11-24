package net.firstwemine1.weaponry.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.firstwemine1.weaponry.client.crossbow.CrossbowPose;
import net.firstwemine1.weaponry.crossbow.WeaponCrossbow;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;

/** First person: vanilla only holds and loads {@code minecraft:crossbow} like a crossbow. */
@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
	@WrapOperation(method = {"evaluateWhichHandsToRender", "selectionUsingItemWhileHoldingBowLike", "isChargedCrossbow"},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"))
	private static boolean weaponry$isCrossbowStatic(ItemStack stack, Item item, Operation<Boolean> original) {
		return CrossbowPose.counts(stack, item) || original.call(stack, item);
	}

	/** NeoForge checks {@code instanceof CrossbowItem} here, which the rapid crossbow isn't. */
	@WrapOperation(method = "renderArmWithItem", constant = @Constant(classValue = CrossbowItem.class))
	private boolean weaponry$isCrossbow(Object item, Operation<Boolean> original) {
		return item instanceof WeaponCrossbow || original.call(item);
	}

	@WrapOperation(method = "isChargedCrossbow",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/CrossbowItem;isCharged(Lnet/minecraft/world/item/ItemStack;)Z"))
	private static boolean weaponry$isChargedStatic(ItemStack stack, Operation<Boolean> original) {
		return CrossbowPose.isCharged(stack) || original.call(stack);
	}

	@WrapOperation(method = "renderArmWithItem",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/CrossbowItem;isCharged(Lnet/minecraft/world/item/ItemStack;)Z"))
	private boolean weaponry$isCharged(ItemStack stack, Operation<Boolean> original) {
		return CrossbowPose.isCharged(stack) || original.call(stack);
	}

	/** First person: the raised blowgun is a tube from under the view out to the crosshair, not an item in the hand. */
	@org.spongepowered.asm.mixin.injection.Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void weaponry$raisedBlowgun(net.minecraft.client.player.AbstractClientPlayer player, float partialTick, float pitch,
			net.minecraft.world.InteractionHand hand, float swingProgress, net.minecraft.world.item.ItemStack stack, float equippedProgress,
			com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector, int light,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (net.firstwemine1.weaponry.client.blowgun.BlowgunClient.raised(player) && player.getUsedItemHand() == hand) {
			net.firstwemine1.weaponry.client.blowgun.BlowgunClient.renderFirstPerson(poseStack, collector, light);
			ci.cancel();
		}
	}
}
