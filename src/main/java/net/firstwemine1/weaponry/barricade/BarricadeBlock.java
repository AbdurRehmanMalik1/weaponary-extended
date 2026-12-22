package net.firstwemine1.weaponry.barricade;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Direction;
import net.minecraft.util.IStringSerializable;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.material.PushReaction;
import net.minecraft.state.StateContainer;
import net.minecraft.state.EnumProperty;
import net.minecraft.pathfinding.PathType;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.shapes.VoxelShape;

/**
 * A barricade: an open wooden frame three blocks wide, set across the placer's view ({@link #FACING} is the way
 * they looked).
 *
 * <ul>
 * <li><b>Hold:</b> 1.5 blocks of collision for anything walking or riding, so it can't be jumped; mobs path
 * around it.</li>
 * <li><b>Open frame:</b> no collision for projectiles, so arrows fly through. An arrow also ignores it when checking
 * whether it's stuck in a block (AbstractArrowMixin), as that check has no entity to go by.</li>
 * <li><b>Fold:</b> the three {@link #PART}s act as one; breaking any of them takes the others with it silently,
 * and the broken one drops the barricade item (loot table: any part).</li>
 * </ul>
 */
public class BarricadeBlock extends HorizontalBlock {
	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

	/** Facing north or south: the frame runs east-west. */
	private static final VoxelShape SHAPE_X = Block.box(0, 0, 5, 16, 16, 11);
	private static final VoxelShape SHAPE_Z = Block.box(5, 0, 0, 11, 16, 16);
	private static final VoxelShape COLLISION_X = Block.box(0, 0, 5, 16, 24, 11);
	private static final VoxelShape COLLISION_Z = Block.box(5, 0, 0, 11, 24, 16);

	public enum Part implements IStringSerializable {
		LEFT("left"), CENTRE("centre"), RIGHT("right");

		private final String name;

		Part(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	public BarricadeBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.CENTRE));
	}

	@Override
	protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART);
	}

	/** Where the centre is, seen from a part. */
	public static BlockPos centre(BlockPos pos, BlockState state) {
		Direction facing = state.getValue(FACING);
		switch (state.getValue(PART)) {
			case LEFT:
				return pos.relative(facing.getClockWise());
			case RIGHT:
				return pos.relative(facing.getCounterClockWise());
			default:
				return pos;
		}
	}

	/** Where a part goes, for a barricade centred on {@code centre}. Left and right as the placer saw them. */
	public static BlockPos partPos(BlockPos centre, Direction facing, Part part) {
		switch (part) {
			case LEFT:
				return centre.relative(facing.getCounterClockWise());
			case RIGHT:
				return centre.relative(facing.getClockWise());
			default:
				return centre;
		}
	}

	private static boolean alongX(BlockState state) {
		return state.getValue(FACING).getAxis() == Direction.Axis.Z;
	}

	@Override
	public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
		return alongX(state) ? SHAPE_X : SHAPE_Z;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
		if (context.getEntity() instanceof ProjectileEntity) {
			return VoxelShapes.empty();
		}
		return alongX(state) ? COLLISION_X : COLLISION_Z;
	}

	@Override
	public boolean isPathfindable(BlockState state, IBlockReader level, BlockPos pos, PathType type) {
		return false;
	}

	@Override
	public BlockState getStateForPlacement(BlockItemUseContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	/** Unfold: the sides go wherever there's room. */
	@Override
	public void setPlacedBy(World level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		Direction facing = state.getValue(FACING);
		for (Part part : new Part[] {Part.LEFT, Part.RIGHT}) {
			BlockPos side = partPos(pos, facing, part);
			if (level.getBlockState(side).getMaterial().isReplaceable() && level.getFluidState(side).isEmpty()) {
				level.setBlock(side, state.setValue(PART, part), 3 /* all */);
			}
		}
	}

	/** Fold: the rest of the barricade goes with the part that went, without dropping anything more. */
	@Override
	public void onRemove(BlockState state, World level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!newState.is(this)) {
			BlockPos centre = centre(pos, state);
			Direction facing = state.getValue(FACING);
			for (Part part : Part.values()) {
				BlockPos other = partPos(centre, facing, part);
				BlockState there = level.getBlockState(other);
				if (!other.equals(pos) && there.is(this) && there.getValue(PART) == part && there.getValue(FACING) == facing) {
					level.setBlock(other, Blocks.AIR.defaultBlockState(), 3 | 32 /* all, no drops */);
					level.levelEvent(2001, other, Block.getId(there));
				}
			}
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	/** Like a fence: mobs don't try to jump it. */
	@Override
	public net.minecraft.pathfinding.PathNodeType getAiPathNodeType(BlockState state, IBlockReader level, BlockPos pos,
			@javax.annotation.Nullable net.minecraft.entity.MobEntity mob) {
		return net.minecraft.pathfinding.PathNodeType.FENCE;
	}

	/** A piston breaks it rather than pushing it. */
	@Override
	public PushReaction getPistonPushReaction(BlockState state) {
		return PushReaction.DESTROY;
	}
}
