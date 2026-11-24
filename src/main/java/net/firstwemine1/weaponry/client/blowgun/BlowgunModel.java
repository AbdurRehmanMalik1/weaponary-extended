package net.firstwemine1.weaponry.client.blowgun;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/**
 * The raised blowgun as a 3D tube, in the head's own space (pixels, Y down, the face at Z = -4): a bone
 * mouthpiece at the lips, three bamboo sections with darker node rings between them, and the dark bore at the
 * far end where the dart comes out. Texture textures/entity/blowgun.png: bamboo (0, 0), node (16, 0),
 * mouthpiece (0, 8), bore (16, 8).
 */
public final class BlowgunModel {
	/** The lips: the tube's centre line starts here, in head space. */
	public static final float MOUTH_Y = -2.0f;
	public static final float MOUTH_Z = -4.2f;
	/** The far end of the tube, where the dart leaves. */
	public static final float MUZZLE_Z = MOUTH_Z - 20.0f;

	private BlowgunModel() {
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		CubeListBuilder tube = CubeListBuilder.create();
		float y = MOUTH_Y - 1.0f;
		// Mouthpiece, a little wider than the tube, against the lips.
		tube.texOffs(0, 8).addBox(-1.25f, MOUTH_Y - 1.25f, MOUTH_Z - 1.6f, 2.5f, 2.5f, 1.6f);
		float z = MOUTH_Z - 1.6f;
		float[] sections = {5.6f, 5.6f, 6.0f};
		for (int i = 0; i < sections.length; i++) {
			tube.texOffs(0, 0).addBox(-1.0f, y, z - sections[i], 2.0f, 2.0f, sections[i]);
			z -= sections[i];
			if (i < sections.length - 1) {
				tube.texOffs(16, 0).addBox(-1.2f, MOUTH_Y - 1.2f, z - 0.4f, 2.4f, 2.4f, 0.4f);
				z -= 0.4f;
			}
		}
		// The bore: a dark spot on the far end.
		tube.texOffs(16, 8).addBox(-0.5f, MOUTH_Y - 0.5f, z - 0.05f, 1.0f, 1.0f, 0.05f);
		mesh.getRoot().addOrReplaceChild("tube", tube, PartPose.ZERO);
		return LayerDefinition.create(mesh, 32, 16);
	}
}
