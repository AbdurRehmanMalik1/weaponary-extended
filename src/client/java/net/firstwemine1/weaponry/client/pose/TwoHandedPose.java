package net.firstwemine1.weaponry.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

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
	 * The hold for this render state's main hand, or null when the arms shouldn't be posed: not a
	 * two-handed weapon, left-handed, or something else is moving the arms (swinging, using an item,
	 * swimming, flying).
	 */
	public static TwoHandedPoseData.Hold active(ArmedEntityRenderState state) {
		if (state.mainArm != HumanoidArm.RIGHT || !(state instanceof HumanoidRenderState humanoid)) {
			return null;
		}
		if (humanoid.attackTime > 0 || humanoid.isUsingItem || humanoid.isVisuallySwimming || humanoid.isFallFlying
				|| humanoid.swimAmount > 0) {
			return null;
		}
		ItemStack stack = ((HeldStack) state).weaponry$mainHandStack();
		if (!(stack.getItem() instanceof WeaponItem weapon) || !weapon.type().twoHanded()) {
			return null;
		}
		return TwoHandedPoseData.HOLDS.get(weapon.type().id());
	}

	/** Puts the arms in the pose. Runs after vanilla has set up the model. */
	public static void apply(HumanoidModel<?> model, HumanoidRenderState state) {
		TwoHandedPoseData.Hold hold = active(state);
		if (hold != null) {
			set(model.rightArm, hold.rightArm);
			set(model.leftArm, hold.leftArm);
		}
	}

	/** Moves the pose stack from the right hand to where the weapon goes; it is then drawn with no display transform. */
	public static void placeItem(PoseStack poseStack, TwoHandedPoseData.Hold hold) {
		float[] t = hold.item;
		poseStack.translate(t[0], t[1], t[2]);
		poseStack.mulPose(new Quaternionf(t[3], t[4], t[5], t[6]));
		poseStack.scale(t[7], t[7], t[7]);
	}

	private static void set(ModelPart part, float[] r) {
		part.xRot = r[0];
		part.yRot = r[1];
		part.zRot = r[2];
	}
}
