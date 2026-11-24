package net.firstwemine1.weaponry.client.mixin;

import net.firstwemine1.weaponry.client.pose.TwoHandedPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Third person: two-handed weapons are held with both arms (see {@link TwoHandedPose}), the open parasol poses the
 * whole player (see ParasolPose) and the raised blowgun the arms (see BlowgunClient).
 */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void weaponry$twoHandedPose(HumanoidRenderState state, CallbackInfo ci) {
		TwoHandedPose.apply((HumanoidModel<?>) (Object) this, state);
		net.minecraft.client.player.AbstractClientPlayer player = net.firstwemine1.weaponry.client.RenderedPlayer.of(state);
		if (player != null) {
			net.firstwemine1.weaponry.client.parasol.ParasolPose.apply((HumanoidModel<?>) (Object) this, player, state.ageInTicks);
			net.firstwemine1.weaponry.client.blowgun.BlowgunClient.pose((HumanoidModel<?>) (Object) this, player);
		}
	}
}
