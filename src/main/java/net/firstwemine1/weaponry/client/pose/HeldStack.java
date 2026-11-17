package net.firstwemine1.weaponry.client.pose;

import net.minecraft.world.item.ItemStack;

/** Added to ArmedEntityRenderState: the main-hand stack, which 1.21.4's render state doesn't keep. */
public interface HeldStack {
	ItemStack weaponry$mainHandStack();

	void weaponry$setMainHandStack(ItemStack stack);
}
