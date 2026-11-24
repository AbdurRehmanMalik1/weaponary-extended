package net.firstwemine1.weaponry.client.blowgun;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.renderer.entity.model.PlayerModel;
import net.minecraft.client.entity.player.AbstractClientPlayerEntity;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.entity.IEntityRenderer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;

/** Third person: the raised blowgun, from the player's lips out along where they look. */
public class BlowgunLayer extends LayerRenderer<AbstractClientPlayerEntity, PlayerModel<AbstractClientPlayerEntity>> {
	public BlowgunLayer(IEntityRenderer<AbstractClientPlayerEntity, PlayerModel<AbstractClientPlayerEntity>> parent) {
		super(parent);
	}

	@Override
	public void render(MatrixStack poseStack, IRenderTypeBuffer buffers, int light, AbstractClientPlayerEntity player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (!BlowgunClient.raised(player) || player.isInvisible()) {
			return;
		}
		poseStack.pushPose();
		getParentModel().head.translateAndRotate(poseStack);
		BlowgunClient.renderTube(poseStack, buffers, light);
		poseStack.popPose();
	}
}
