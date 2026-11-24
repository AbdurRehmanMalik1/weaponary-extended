package net.firstwemine1.weaponry.mixin.client;

import net.firstwemine1.weaponry.client.blowgun.BlowgunLayer;
import net.firstwemine1.weaponry.client.parasol.ParasolLayer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the open parasol's canopy and the raised blowgun's tube to every player (Fabric API has no layer event on 1.16.5). */
@Mixin(PlayerRenderer.class)
abstract class PlayerRendererLayersMixin extends LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private PlayerRendererLayersMixin() {
		super(null, null, 0);
	}

	@Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;Z)V", at = @At("TAIL"))
	private void weaponry$layers(EntityRenderDispatcher dispatcher, boolean slim, CallbackInfo ci) {
		addLayer(new ParasolLayer(this));
		addLayer(new BlowgunLayer(this));
	}
}
