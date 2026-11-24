package net.firstwemine1.weaponry.client.blowgun;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.firstwemine1.weaponry.client.RenderedPlayer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Third person: the raised blowgun, from the player's lips out along where they look. */
public class BlowgunLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	public BlowgunLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		AbstractClientPlayer player = RenderedPlayer.of(state);
		if (player == null || !BlowgunClient.raised(player) || state.isInvisible) {
			return;
		}
		poseStack.pushPose();
		getParentModel().head.translateAndRotate(poseStack);
		BlowgunClient.renderTube(poseStack, collector, light);
		poseStack.popPose();
	}
}
