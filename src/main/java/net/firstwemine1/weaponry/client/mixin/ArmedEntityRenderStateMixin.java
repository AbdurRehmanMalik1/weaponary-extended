package net.firstwemine1.weaponry.client.mixin;

import net.firstwemine1.weaponry.client.pose.HeldStack;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the main-hand stack on the render state, so the two-handed pose knows which weapon is held. */
@Mixin(ArmedEntityRenderState.class)
abstract class ArmedEntityRenderStateMixin implements HeldStack {
	@Unique
	private ItemStack weaponry$mainHand = ItemStack.EMPTY;

	@Override
	public ItemStack weaponry$mainHandStack() {
		return weaponry$mainHand;
	}

	@Override
	public void weaponry$setMainHandStack(ItemStack stack) {
		weaponry$mainHand = stack;
	}

	@Inject(method = "extractArmedEntityRenderState", at = @At("TAIL"))
	private static void weaponry$keepMainHand(LivingEntity entity, ArmedEntityRenderState state, ItemModelResolver resolver,
			CallbackInfo ci) {
		((HeldStack) state).weaponry$setMainHandStack(entity.getMainHandItem());
	}
}
