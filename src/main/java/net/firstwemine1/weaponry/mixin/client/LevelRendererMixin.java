package net.firstwemine1.weaponry.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.firstwemine1.weaponry.client.parasol.ParasolRainSound;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * While rain falls on your own open parasol, the surrounding rain is quieter, so the rain on the canopy
 * (ParasolRainSound) stands out, as if you were under it.
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@WrapOperation(method = "tickRain", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/ClientLevel;playLocalSound(Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V"))
	private void weaponry$quieterUnderParasol(ClientLevel level, BlockPos pos, SoundEvent sound, SoundSource source, float volume,
			float pitch, boolean distanceDelay, Operation<Void> original) {
		net.minecraft.client.player.LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && ParasolRainSound.wanted(player)) {
			volume *= ParasolRainSound.SURROUNDING_RAIN;
		}
		original.call(level, pos, sound, source, volume, pitch, distanceDelay);
	}
}
