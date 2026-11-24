package net.firstwemine1.weaponry.caltrops;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Direction;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraft.world.IWorld;
import net.minecraft.world.IWorldReader;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateContainer;
import net.minecraft.state.IntegerProperty;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.shapes.VoxelShape;

/**
 * A patch of caltrops lying on the ground: flat, no collision.
 *
 * <ul>
 * <li><b>Spikes:</b> anything walking through takes {@link #DAMAGE} (the usual hurt cooldown makes that at most
 * once every half second) and moves at 40% speed while in it.</li>
 * <li><b>Tread Lightly:</b> a sneaking player crosses unhurt and unslowed.</li>
 * <li>A patch holds {@link #MAX_CHARGES} caltrops ({@link #CHARGES}); each hit uses one up, and you see one fewer
 * on the ground. When the last is used, the patch is gone.</li>
 * <li>Breaking an untouched patch (all charges left) picks it back up as a caltrop; a used one is ruined (loot table
 * blocks/caltrops).</li>
 * </ul>
 */
public class CaltropsBlock extends Block {
	public static final int MAX_CHARGES = 4;
	/** How many caltrops are left in the patch. */
	public static final IntegerProperty CHARGES = IntegerProperty.create("charges", 1, MAX_CHARGES);
	public static final float DAMAGE = 2.0f;
	/** Movement while in the patch: 40% sideways (and a little less jump). */
	private static final Vector3d SLOW = new Vector3d(0.4, 0.75, 0.4);
	/** Only things down at the spikes are hit, not something jumping or flying through the space above. */
	private static final double REACH = 0.3;
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

	public CaltropsBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(CHARGES, MAX_CHARGES));
	}

	@Override
	protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
		builder.add(CHARGES);
	}

	/** Mobs path around the patch like a sweet berry bush: it hurts to stand in. */
	@Override
	public net.minecraft.pathfinding.PathNodeType getAiPathNodeType(BlockState state, IBlockReader level, BlockPos pos,
			@javax.annotation.Nullable net.minecraft.entity.MobEntity mob) {
		return net.minecraft.pathfinding.PathNodeType.DAMAGE_OTHER;
	}


	@Override
	public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
		return SHAPE;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
		return VoxelShapes.empty();
	}

	@Override
	public boolean canSurvive(BlockState state, IWorldReader level, BlockPos pos) {
		BlockPos below = pos.below();
		return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
	}

	@Override
	public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, IWorld level,
			BlockPos pos, BlockPos neighborPos) {
		return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
				: super.updateShape(state, direction, neighbor, level, pos, neighborPos);
	}

	/** Tread Lightly: a sneaking player is safe. Mobs never sneak. */
	public static boolean treadsLightly(Entity entity) {
		return entity instanceof PlayerEntity && entity.isShiftKeyDown();
	}

	@Override
	public void entityInside(BlockState state, World level, BlockPos pos, Entity entity) {
		if (!(entity instanceof LivingEntity) || entity.getY() > pos.getY() + REACH || treadsLightly(entity)) {
			return;
		}
		LivingEntity living = (LivingEntity) entity;
		// Both sides: the client moves its own player, so it has to feel the slowdown too.
		entity.makeStuckInBlock(state, SLOW);
		if (level.isClientSide || !living.hurt(Caltrops.DAMAGE, DAMAGE)) {
			return;
		}
		BlockState current = level.getBlockState(pos);
		if (!current.is(this)) {
			return;
		}
		int left = current.getValue(CHARGES) - 1;
		if (left <= 0) {
			level.destroyBlock(pos, false);
			level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundCategory.BLOCKS, 1.0f, 1.2f);
		} else {
			level.setBlock(pos, current.setValue(CHARGES, left), 2);
		}
	}
}
