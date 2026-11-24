package net.firstwemine1.weaponry.client.blowgun;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Third person: the raised blowgun, from the player's lips out along where they look. */
public class BlowgunLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public BlowgunLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack poseStack, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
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
