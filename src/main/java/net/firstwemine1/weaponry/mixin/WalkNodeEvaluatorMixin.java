package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockReader;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.WalkNodeProcessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Next to a cheval de frise is risky (DANGER_OTHER), like next to a sweet berry bush, so mobs keep their distance.
 * The block itself is DAMAGE_OTHER (ChevalDeFriseBlock.getAiPathNodeType); Forge 1.18.2 has no hook for neighbours.
 */
@Mixin(WalkNodeProcessor.class)
abstract class WalkNodeEvaluatorMixin {
	@Inject(method = "checkNeighbourBlocks", at = @At("HEAD"), cancellable = true)
	private static void weaponry$nearCheval(IBlockReader level, BlockPos.Mutable pos, PathNodeType type,
			CallbackInfoReturnable<PathNodeType> cir) {
		if (type != PathNodeType.WALKABLE) {
			return;
		}
		BlockPos.Mutable near = new BlockPos.Mutable();
		for (int x = -1; x <= 1; x++) {
			for (int y = -1; y <= 1; y++) {
				for (int z = -1; z <= 1; z++) {
					if ((x != 0 || z != 0) && level.getBlockState(near.setWithOffset(pos, x, y, z)).is(ChevalDeFrise.BLOCK)) {
						cir.setReturnValue(PathNodeType.DANGER_OTHER);
						return;
					}
				}
			}
		}
	}
}
