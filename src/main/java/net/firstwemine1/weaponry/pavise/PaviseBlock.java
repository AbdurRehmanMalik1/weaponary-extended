package net.firstwemine1.weaponry.pavise;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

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
public class PaviseBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<PaviseBlock> CODEC = simpleCodec(PaviseBlock::new);
	public static final int MAX_HITS = 24;
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	/** Projectile hits taken so far (lower half). */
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
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HALF, WEAR);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		int facing = state.getValue(FACING).get2DDataValue();
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER[facing] : UPPER[facing];
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		Level level = context.getLevel();
		if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)) {
			return null;
		}
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
			BlockState below = level.getBlockState(pos.below());
			return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER;
		}
		BlockPos below = pos.below();
		return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
			BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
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
		return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
	}

	/** In creative, breaking the upper half mustn't drop the item from the lower one (as with a door). */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && player.isCreative() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
			BlockPos below = pos.below();
			BlockState lower = level.getBlockState(below);
			if (lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER) {
				level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
				level.levelEvent(player, 2001, below, Block.getId(lower));
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	/** Wear: counts the hit on the lower half; the last one breaks the pavise without a drop. */
	@Override
	protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
		if (level.isClientSide()) {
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
			level.playSound(null, lowerPos, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 0.7f, 1.2f);
		} else {
			level.setBlock(lowerPos, lower.setValue(WEAR, wear), Block.UPDATE_CLIENTS);
		}
	}
}
