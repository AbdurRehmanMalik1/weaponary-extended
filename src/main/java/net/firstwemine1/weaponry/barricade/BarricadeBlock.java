package net.firstwemine1.weaponry.barricade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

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
public class BarricadeBlock extends HorizontalDirectionalBlock {
	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

	/** Facing north or south: the frame runs east-west. */
	private static final VoxelShape SHAPE_X = Block.box(0, 0, 5, 16, 16, 11);
	private static final VoxelShape SHAPE_Z = Block.box(5, 0, 0, 11, 16, 16);
	private static final VoxelShape COLLISION_X = Block.box(0, 0, 5, 16, 24, 11);
	private static final VoxelShape COLLISION_Z = Block.box(5, 0, 0, 11, 24, 16);

	public enum Part implements StringRepresentable {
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
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART);
	}

	/** Where the centre is, seen from a part. */
	public static BlockPos centre(BlockPos pos, BlockState state) {
		Direction facing = state.getValue(FACING);
		return switch (state.getValue(PART)) {
			case LEFT -> pos.relative(facing.getClockWise());
			case CENTRE -> pos;
			case RIGHT -> pos.relative(facing.getCounterClockWise());
		};
	}

	/** Where a part goes, for a barricade centred on {@code centre}. Left and right as the placer saw them. */
	public static BlockPos partPos(BlockPos centre, Direction facing, Part part) {
		return switch (part) {
			case LEFT -> centre.relative(facing.getCounterClockWise());
			case CENTRE -> centre;
			case RIGHT -> centre.relative(facing.getClockWise());
		};
	}

	private static boolean alongX(BlockState state) {
		return state.getValue(FACING).getAxis() == Direction.Axis.Z;
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return alongX(state) ? SHAPE_X : SHAPE_Z;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (context instanceof EntityCollisionContext entityContext && entityContext.getEntity() instanceof Projectile) {
			return Shapes.empty();
		}
		return alongX(state) ? COLLISION_X : COLLISION_Z;
	}

	@Override
	public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
		return false;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	/** Unfold: the sides go wherever there's room. */
	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		Direction facing = state.getValue(FACING);
		for (Part part : new Part[] {Part.LEFT, Part.RIGHT}) {
			BlockPos side = partPos(pos, facing, part);
			if (level.getBlockState(side).getMaterial().isReplaceable() && level.getFluidState(side).isEmpty()) {
				level.setBlock(side, state.setValue(PART, part), Block.UPDATE_ALL);
			}
		}
	}

	/** Fold: the rest of the barricade goes with the part that went, without dropping anything more. */
	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!newState.is(this)) {
			BlockPos centre = centre(pos, state);
			Direction facing = state.getValue(FACING);
			for (Part part : Part.values()) {
				BlockPos other = partPos(centre, facing, part);
				BlockState there = level.getBlockState(other);
				if (!other.equals(pos) && there.is(this) && there.getValue(PART) == part && there.getValue(FACING) == facing) {
					level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
					level.levelEvent(2001, other, Block.getId(there));
				}
			}
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	/** Like a fence: mobs don't try to jump it. */
	@Override
	public net.minecraft.world.level.pathfinder.BlockPathTypes getAiPathNodeType(BlockState state, BlockGetter level, BlockPos pos,
			@org.jetbrains.annotations.Nullable net.minecraft.world.entity.Mob mob) {
		return net.minecraft.world.level.pathfinder.BlockPathTypes.FENCE;
	}

	/** A piston breaks it rather than pushing it. */
	@Override
	public PushReaction getPistonPushReaction(BlockState state) {
		return PushReaction.DESTROY;
	}
}
