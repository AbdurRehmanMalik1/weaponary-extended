package net.firstwemine1.weaponry.client.parasol;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.util.math.vector.Quaternion;
import net.firstwemine1.weaponry.parasol.Parasol;
import net.firstwemine1.weaponry.parasol.ParasolPoseData;
import net.minecraft.client.renderer.entity.model.PlayerModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.client.entity.player.AbstractClientPlayerEntity;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.IEntityRenderer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Third person: the open parasol, canopy and shaft, where {@link ParasolPose} puts the hands. Drawn in the
 * player model's own space, so it turns with the player.
 */
public class ParasolLayer extends LayerRenderer<AbstractClientPlayerEntity, PlayerModel<AbstractClientPlayerEntity>> {
	private final ModelRenderer canopy;
	private final ModelRenderer shaft;

	public ParasolLayer(IEntityRenderer<AbstractClientPlayerEntity, PlayerModel<AbstractClientPlayerEntity>> parent) {
		super(parent);
		this.canopy = ParasolCanopyModel.createCanopy();
		this.shaft = ParasolCanopyModel.createShaft();
	}

	@Override
	public void render(MatrixStack poseStack, IRenderTypeBuffer buffers, int light, AbstractClientPlayerEntity player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (!Parasol.open(player) || player.isInvisible()) {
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
		IVertexBuilder consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(ParasolClient.TEXTURE));
		poseStack.pushPose();
		poseStack.translate(data[at] / 16.0f, data[at + 1] / 16.0f, data[at + 2] / 16.0f);
		poseStack.mulPose(new Quaternion(data[at + 3], data[at + 4], data[at + 5], data[at + 6]));
		canopy.render(poseStack, consumer, light, OverlayTexture.NO_OVERLAY);
		poseStack.scale(1.0f, data[at + 7], 1.0f);
		shaft.render(poseStack, consumer, light, OverlayTexture.NO_OVERLAY);
		poseStack.popPose();
	}
}
