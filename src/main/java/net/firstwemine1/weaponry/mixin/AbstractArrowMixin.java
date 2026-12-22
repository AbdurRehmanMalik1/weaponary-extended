package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.barricade.Barricade;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractArrow.class)
abstract class AbstractArrowMixin {
	/** The barricade is an open frame: an arrow passing through isn't stuck in it. */
	@Redirect(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/state/BlockState;getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
	private VoxelShape weaponry$throughBarricade(BlockState state, BlockGetter level, BlockPos pos) {
		return state.is(Barricade.BLOCK) ? Shapes.empty() : state.getCollisionShape(level, pos);
	}
}
