package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.barricade.Barricade;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.projectile.AbstractArrowEntity;
import net.minecraft.world.IBlockReader;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractArrowEntity.class)
abstract class AbstractArrowMixin {
	/** The barricade is an open frame: an arrow passing through isn't stuck in it. */
	@Redirect(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/block/BlockState;getCollisionShape(Lnet/minecraft/world/IBlockReader;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/shapes/VoxelShape;"))
	private VoxelShape weaponry$throughBarricade(BlockState state, IBlockReader level, BlockPos pos) {
		return state.is(Barricade.BLOCK) ? VoxelShapes.empty() : state.getCollisionShape(level, pos);
	}
}
