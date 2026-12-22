package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Next to a cheval de frise is risky (DANGER_OTHER), like next to a sweet berry bush, so mobs keep their distance.
 * The block itself is DAMAGE_OTHER (ChevalDeFriseBlock.getAiPathNodeType); Forge 1.18.2 has no hook for neighbours.
 */
@Mixin(WalkNodeEvaluator.class)
abstract class WalkNodeEvaluatorMixin {
	@Inject(method = "checkNeighbourBlocks", at = @At("HEAD"), cancellable = true)
	private static void weaponry$nearCheval(BlockGetter level, BlockPos.MutableBlockPos pos, BlockPathTypes type,
			CallbackInfoReturnable<BlockPathTypes> cir) {
		if (type != BlockPathTypes.WALKABLE) {
			return;
		}
		BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
		for (int x = -1; x <= 1; x++) {
			for (int y = -1; y <= 1; y++) {
				for (int z = -1; z <= 1; z++) {
					if ((x != 0 || z != 0) && level.getBlockState(near.setWithOffset(pos, x, y, z)).is(ChevalDeFrise.BLOCK)) {
						cir.setReturnValue(BlockPathTypes.DANGER_OTHER);
						return;
					}
				}
			}
		}
	}
}
