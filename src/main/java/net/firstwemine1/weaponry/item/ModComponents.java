package net.firstwemine1.weaponry.item;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Item data the mod keeps on a stack. 1.20.1 has no data components, so each value is an int in the stack's NBT
 * (synced with the stack), read and written through the helpers below.
 */
public final class ModComponents {
	/**
	 * How far an open parasol is tipped, in degrees up from the forward horizontal (see ParasolPoseData). Set to the
	 * default each time it opens, changed by scrolling, and synced so other players see the tilt.
	 */
	public static final String PARASOL_TILT = "weaponry:parasol_tilt";
	/** Which dart type a blowgun is loaded with (the DartType's ordinal). Set by scrolling while raised, or the key. */
	public static final String SELECTED_DART = "weaponry:selected_dart";

	private ModComponents() {
	}

	/** The value under {@code key}, or {@code null} if the stack doesn't have one. */
	public static @Nullable Integer get(ItemStack stack, String key) {
		return stack.getTag() != null && stack.getTag().contains(key) ? stack.getTag().getInt(key) : null;
	}

	public static int getOrDefault(ItemStack stack, String key, int fallback) {
		Integer value = get(stack, key);
		return value != null ? value : fallback;
	}

	public static void set(ItemStack stack, String key, int value) {
		stack.getOrCreateTag().putInt(key, value);
	}
}
