package net.firstwemine1.weaponry.caltrops;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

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
	public static final MapCodec<CaltropsBlock> CODEC = simpleCodec(CaltropsBlock::new);
	public static final int MAX_CHARGES = 4;
	/** How many caltrops are left in the patch. */
	public static final IntegerProperty CHARGES = IntegerProperty.create("charges", 1, MAX_CHARGES);
	public static final float DAMAGE = 2.0f;
	/** Movement while in the patch: 40% sideways (and a little less jump). */
	private static final Vec3 SLOW = new Vec3(0.4, 0.75, 0.4);
	/** Only things down at the spikes are hit, not something jumping or flying through the space above. */
	private static final double REACH = 0.3;
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

	public CaltropsBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(CHARGES, MAX_CHARGES));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	/** Mobs path around the patch like a sweet berry bush: it hurts to stand in. */
	@Override
	public net.minecraft.world.level.pathfinder.PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos,
			@org.jetbrains.annotations.Nullable net.minecraft.world.entity.Mob mob) {
		return net.minecraft.world.level.pathfinder.PathType.DAMAGING;
	}

	/** Next to the patch is risky too. */
	@Override
	public net.minecraft.world.level.pathfinder.PathType getAdjacentBlockPathType(BlockState state, BlockGetter level, BlockPos pos,
			@org.jetbrains.annotations.Nullable net.minecraft.world.entity.Mob mob, net.minecraft.world.level.pathfinder.PathType originalType) {
		return net.minecraft.world.level.pathfinder.PathType.DAMAGING_IN_NEIGHBOR;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CHARGES);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockPos below = pos.below();
		return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
			BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
		return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
				: super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
	}

	/** Tread Lightly: a sneaking player is safe. Mobs never sneak. */
	public static boolean treadsLightly(Entity entity) {
		return entity instanceof Player player && player.isShiftKeyDown();
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
			net.minecraft.world.entity.InsideBlockEffectApplier effects, boolean pastEdges) {
		if (!(entity instanceof LivingEntity living) || entity.getY() > pos.getY() + REACH || treadsLightly(entity)) {
			return;
		}
		// Both sides: the client moves its own player, so it has to feel the slowdown too.
		entity.makeStuckInBlock(state, SLOW);
		if (!(level instanceof net.minecraft.server.level.ServerLevel server)
				|| !living.hurtServer(server, living.damageSources().source(Caltrops.DAMAGE), DAMAGE)) {
			return;
		}
		BlockState current = level.getBlockState(pos);
		if (!current.is(this)) {
			return;
		}
		int left = current.getValue(CHARGES) - 1;
		if (left <= 0) {
			level.destroyBlock(pos, false);
			level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.0f, 1.2f);
		} else {
			level.setBlock(pos, current.setValue(CHARGES, left), Block.UPDATE_CLIENTS);
		}
	}
}
