package net.firstwemine1.weaponry.client.pose;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.util.math.vector.Quaternion;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.util.HandSide;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

/**
 * How the arms hold each two-handed weapon in third person, with both hands on it. The weapons come in
 * groups, each with its own pose: thrusting polearms (pike, lance) in a level guard, bladed polearms
 * (halberd, glaive, scythe) at the port, two-handed blades (greatsword, scimitar) in a middle guard, and
 * heavy hafted weapons (war hammer, battle axe) held ready. The data is generated from the Blockbench poses
 * in {@code blockbench/weaponry} (see {@link TwoHandedPoseData}).
 *
 * <p>Written for right-handed players. Left-handed players keep the vanilla hold for now.
 */
public final class TwoHandedPose {
	private TwoHandedPose() {
	}

	/**
	 * The hold for this entity's main hand, or null when the arms shouldn't be posed: not a two-handed
	 * weapon, left-handed, or something else is moving the arms (swinging, using an item, swimming, flying).
	 */
	public static TwoHandedPoseData.Hold active(LivingEntity entity, float attackTime) {
		if (entity.getMainArm() != HandSide.RIGHT || attackTime > 0 || entity.isUsingItem()
				|| entity.isVisuallySwimming() || entity.isFallFlying()) {
			return null;
		}
		ItemStack stack = entity.getMainHandItem();
		if (!(stack.getItem() instanceof WeaponItem)) {
			return null;
		}
		WeaponItem weapon = (WeaponItem) stack.getItem();
		return weapon.type().twoHanded() ? TwoHandedPoseData.HOLDS.get(weapon.type().id()) : null;
	}

	/** Puts the arms in the pose. Runs after vanilla has set up the model. */
	public static void apply(BipedModel<?> model, LivingEntity entity) {
		TwoHandedPoseData.Hold hold = active(entity, model.attackTime);
		if (hold != null) {
			set(model.rightArm, hold.rightArm);
			set(model.leftArm, hold.leftArm);
		}
	}

	/** Moves the pose stack from the right hand to where the weapon goes; it is then drawn with no display transform. */
	public static void placeItem(MatrixStack poseStack, TwoHandedPoseData.Hold hold) {
		float[] t = hold.item;
		poseStack.translate((double) t[0], (double) t[1], (double) t[2]);
		poseStack.mulPose(new Quaternion(t[3], t[4], t[5], t[6]));
		poseStack.scale(t[7], t[7], t[7]);
	}

	private static void set(ModelRenderer part, float[] r) {
		part.xRot = r[0];
		part.yRot = r[1];
		part.zRot = r[2];
	}
}
