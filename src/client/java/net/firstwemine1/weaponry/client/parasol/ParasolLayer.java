package net.firstwemine1.weaponry.client.parasol;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Quaternionf;
import net.firstwemine1.weaponry.parasol.Parasol;
import net.firstwemine1.weaponry.parasol.ParasolPoseData;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.firstwemine1.weaponry.client.RenderedPlayer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Third person: the open parasol, canopy and shaft, where {@link ParasolPose} puts the hands. Drawn in the
 * player model's own space, so it turns with the player.
 */
public class ParasolLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private final ModelPart canopy;
	private final ModelPart shaft;

	public ParasolLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityModelSet models) {
		super(parent);
		ModelPart root = models.bakeLayer(ParasolClient.LAYER);
		this.canopy = ParasolCanopyModel.canopy(root);
		this.shaft = ParasolCanopyModel.shaft(root);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		AbstractClientPlayer player = RenderedPlayer.of(state);
		float partialTick = RenderedPlayer.partialTick(state);
		if (player == null || !Parasol.open(player) || state.isInvisible) {
			return;
		}
		float[] data;
		int at;
		if (Parasol.canopy(player)) {
			data = ParasolPoseData.at(ParasolClient.drawnTilt(player, partialTick));
			at = ParasolPoseData.CANOPY;
		} else {
			data = ParasolPoseData.DRIFT;
			at = 12;
		}
		poseStack.pushPose();
		poseStack.translate(data[at] / 16.0f, data[at + 1] / 16.0f, data[at + 2] / 16.0f);
		poseStack.mulPose(new Quaternionf(data[at + 3], data[at + 4], data[at + 5], data[at + 6]));
		collector.submitModelPart(canopy, poseStack, RenderTypes.entityCutoutNoCull(ParasolClient.TEXTURE), light, OverlayTexture.NO_OVERLAY, null);
		poseStack.scale(1.0f, data[at + 7], 1.0f);
		collector.submitModelPart(shaft, poseStack, RenderTypes.entityCutoutNoCull(ParasolClient.TEXTURE), light, OverlayTexture.NO_OVERLAY, null);
		poseStack.popPose();
	}
}
