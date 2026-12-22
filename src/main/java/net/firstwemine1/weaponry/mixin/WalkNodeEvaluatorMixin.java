package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.barricade.Barricade;
import net.firstwemine1.weaponry.caltrops.Caltrops;
import net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mobs see a caltrops patch or a cheval de frise like a sweet berry bush: standing in it hurts (DAMAGE_OTHER) and
 * next to it is risky (DANGER_OTHER), so they path around it. A barricade is a fence to them (FENCE). Later Fabric API versions do this with LandPathNodeTypesRegistry.
 */
@Mixin(WalkNodeEvaluator.class)
abstract class WalkNodeEvaluatorMixin {
	@Inject(method = "getBlockPathTypeRaw", at = @At("HEAD"), cancellable = true)
	private static void weaponry$caltrops(BlockGetter level, BlockPos pos, CallbackInfoReturnable<BlockPathTypes> cir) {
		BlockState state = level.getBlockState(pos);
		if (state.is(Caltrops.BLOCK) || state.is(ChevalDeFrise.BLOCK)) {
			cir.setReturnValue(BlockPathTypes.DAMAGE_OTHER);
		} else if (state.is(Barricade.BLOCK)) {
			// Like a fence: mobs don't try to jump it.
			cir.setReturnValue(BlockPathTypes.FENCE);
		}
	}

	@Inject(method = "checkNeighbourBlocks", at = @At("HEAD"), cancellable = true)
	private static void weaponry$nearCaltrops(BlockGetter level, BlockPos.MutableBlockPos pos, BlockPathTypes type,
			CallbackInfoReturnable<BlockPathTypes> cir) {
		if (type != BlockPathTypes.WALKABLE) {
			return;
		}
		BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
		for (int x = -1; x <= 1; x++) {
			for (int y = -1; y <= 1; y++) {
				for (int z = -1; z <= 1; z++) {
					if ((x != 0 || z != 0) && level.getBlockState(near.setWithOffset(pos, x, y, z)).is(Caltrops.BLOCK)
							|| level.getBlockState(near).is(ChevalDeFrise.BLOCK)) {
						cir.setReturnValue(BlockPathTypes.DANGER_OTHER);
						return;
					}
				}
			}
		}
	}
}
