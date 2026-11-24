package net.firstwemine1.weaponry.client.parasol;

import net.firstwemine1.weaponry.parasol.Parasol;
import net.firstwemine1.weaponry.parasol.ParasolPoseData;
import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Third person: the player under the open parasol. Under the canopy every part is posed (body bent over,
 * legs, head looking ahead, both hands on the shaft), blended for the drawn tilt from {@link ParasolPoseData}.
 * In Drift only the arms are posed, holding the parasol up overhead.
 */
public final class ParasolPose {
	private ParasolPose() {
	}

	/** Runs after vanilla has set up the model. */
	public static void apply(BipedModel<?> model, LivingEntity entity, float ageInTicks) {
		if (!(entity instanceof PlayerEntity) || !Parasol.open(entity)) {
			return;
		}
		if (Parasol.canopy(entity)) {
			float partialTick = ageInTicks - MathHelper.floor(ageInTicks);
			float[] row = ParasolPoseData.at(ParasolClient.drawnTilt(entity, partialTick));
			int p = ParasolPoseData.PARTS;
			set(model.head, row, p);
			set(model.body, row, p + 6);
			set(model.rightArm, row, p + 12);
			set(model.leftArm, row, p + 18);
			set(model.rightLeg, row, p + 24);
			set(model.leftLeg, row, p + 30);
			model.hat.copyFrom(model.head);
		} else {
			set(model.rightArm, ParasolPoseData.DRIFT, 0);
			set(model.leftArm, ParasolPoseData.DRIFT, 6);
		}
	}

	private static void set(ModelRenderer part, float[] row, int at) {
		part.x = row[at];
		part.y = row[at + 1];
		part.z = row[at + 2];
		part.xRot = row[at + 3];
		part.yRot = row[at + 4];
		part.zRot = row[at + 5];
	}
}
