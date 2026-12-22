package net.firstwemine1.weaponry.pavise;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Direction;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraft.world.IWorld;
import net.minecraft.world.IWorldReader;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.material.PushReaction;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.state.properties.DoubleBlockHalf;
import net.minecraft.state.EnumProperty;
import net.minecraft.state.IntegerProperty;
import net.minecraft.pathfinding.PathType;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;

/**
 * The pavise: a tall wooden shield standing on the far side of its block, 1.5 blocks tall, in two halves like a door.
 * {@link #FACING} is the way the placer looked, so the panel faces away from them.
 *
 * <ul>
 * <li><b>Wear:</b> every projectile hit adds one to {@link #WEAR} (kept on the lower half). The
 * {@link #MAX_HITS}th hit breaks it, with no drop.</li>
 * <li><b>Pick Up:</b> broken any other way, it drops itself (loot table: lower half only; breaking the upper half
 * takes the lower with it, as with a door).</li>
 * </ul>
 */
public class PaviseBlock extends HorizontalBlock {
	public static final int MAX_HITS = 24;
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	/** ProjectileEntity hits taken so far (lower half). */
	public static final IntegerProperty WEAR = IntegerProperty.create("wear", 0, MAX_HITS - 1);
	private static final int THICKNESS = 3;
	/** Lower half: a full block tall. Upper half: half a block. Indexed by facing (2D data value). */
	private static final VoxelShape[] LOWER = shapes(16);
	private static final VoxelShape[] UPPER = shapes(8);

	public PaviseBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
				.setValue(HALF, DoubleBlockHalf.LOWER).setValue(WEAR, 0));
	}

	private static VoxelShape[] shapes(int height) {
		VoxelShape[] shapes = new VoxelShape[4];
		shapes[Direction.SOUTH.get2DDataValue()] = Block.box(0, 0, 16 - THICKNESS, 16, height, 16);
		shapes[Direction.WEST.get2DDataValue()] = Block.box(0, 0, 0, THICKNESS, height, 16);
		shapes[Direction.NORTH.get2DDataValue()] = Block.box(0, 0, 0, 16, height, THICKNESS);
		shapes[Direction.EAST.get2DDataValue()] = Block.box(16 - THICKNESS, 0, 0, 16, height, 16);
		return shapes;
	}

	@Override
	protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
		builder.add(FACING, HALF, WEAR);
	}

	@Override
	public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
		int facing = state.getValue(FACING).get2DDataValue();
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER[facing] : UPPER[facing];
	}

	@Override
	public BlockState getStateForPlacement(BlockItemUseContext context) {
		BlockPos pos = context.getClickedPos();
		World level = context.getLevel();
		if (pos.getY() >= level.getMaxBuildHeight() - 1 || !level.getBlockState(pos.above()).canBeReplaced(context)) {
			return null;
		}
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	@Override
	public void setPlacedBy(World level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3 /* all */);
	}

	@Override
	public boolean canSurvive(BlockState state, IWorldReader level, BlockPos pos) {
		if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
			BlockState below = level.getBlockState(pos.below());
			return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER;
		}
		BlockPos below = pos.below();
		return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
	}

	@Override
	public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, IWorld level,
			BlockPos pos, BlockPos neighborPos) {
		DoubleBlockHalf half = state.getValue(HALF);
		if (direction.getAxis() == Direction.Axis.Y && (half == DoubleBlockHalf.LOWER) == (direction == Direction.UP)) {
			// The other half: it has to be there, and the upper half keeps the lower's facing.
			if (!neighbor.is(this) || neighbor.getValue(HALF) == half) {
				return Blocks.AIR.defaultBlockState();
			}
			return state;
		}
		if (half == DoubleBlockHalf.LOWER && direction == Direction.DOWN && !canSurvive(state, level, pos)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
	}

	/** In creative, breaking the upper half mustn't drop the item from the lower one (as with a door). */
	@Override
	public void playerWillDestroy(World level, BlockPos pos, BlockState state, PlayerEntity player) {
		if (!level.isClientSide && player.isCreative() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
			BlockPos below = pos.below();
			BlockState lower = level.getBlockState(below);
			if (lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER) {
				level.setBlock(below, Blocks.AIR.defaultBlockState(), 3 | 32 /* all, no drops */);
				level.levelEvent(player, 2001, below, Block.getId(lower));
			}
		}
		super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	public boolean isPathfindable(BlockState state, IBlockReader level, BlockPos pos, PathType type) {
		return false;
	}

	/** Wear: counts the hit on the lower half; the last one breaks the pavise without a drop. */
	@Override
	public void onProjectileHit(World level, BlockState state, BlockRayTraceResult hit, ProjectileEntity projectile) {
		if (level.isClientSide) {
			return;
		}
		BlockPos lowerPos = state.getValue(HALF) == DoubleBlockHalf.LOWER ? hit.getBlockPos() : hit.getBlockPos().below();
		BlockState lower = level.getBlockState(lowerPos);
		if (!lower.is(this) || lower.getValue(HALF) != DoubleBlockHalf.LOWER) {
			return;
		}
		int wear = lower.getValue(WEAR) + 1;
		if (wear >= MAX_HITS) {
			level.destroyBlock(lowerPos, false);
			level.playSound(null, lowerPos, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundCategory.BLOCKS, 0.7f, 1.2f);
		} else {
			level.setBlock(lowerPos, lower.setValue(WEAR, wear), 2 /* clients */);
		}
	}

	/** A piston breaks it rather than pushing it. */
	@Override
	public PushReaction getPistonPushReaction(BlockState state) {
		return PushReaction.DESTROY;
	}
}
