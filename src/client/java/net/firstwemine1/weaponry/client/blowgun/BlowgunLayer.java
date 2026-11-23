package net.firstwemine1.weaponry.client.blowgun;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.firstwemine1.weaponry.client.RenderedPlayer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Third person: the raised blowgun, from the player's lips out along where they look. */
public class BlowgunLayer extends RenderLayer<PlayerRenderState, PlayerModel> {
	public BlowgunLayer(RenderLayerParent<PlayerRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack poseStack, MultiBufferSource buffers, int light, PlayerRenderState state, float yRot, float xRot) {
		AbstractClientPlayer player = RenderedPlayer.of(state);
		if (player == null || !BlowgunClient.raised(player) || state.isInvisible) {
			return;
		}
		poseStack.pushPose();
		getParentModel().head.translateAndRotate(poseStack);
		BlowgunClient.renderTube(poseStack, buffers, light);
		poseStack.popPose();
	}
}
