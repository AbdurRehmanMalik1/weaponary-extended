package net.firstwemine1.weaponry.chevaldefrise;

import net.firstwemine1.weaponry.combat.Motion;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Direction;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.potion.EffectInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.horse.AbstractHorseEntity;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraft.block.Block;
import net.minecraft.block.HorizontalBlock;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateContainer;
import net.minecraft.pathfinding.PathType;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;

/**
 * A cheval de frise: a log studded with stakes, set across the placer's view ({@link #FACING} is the way they
 * looked; the log runs crosswise).
 *
 * <ul>
 * <li><b>Spikes:</b> collision 1 px inside the block, as with a cactus, so touching it counts as being in it:
 * {@link #DAMAGE}, at most once per hurt cooldown.</li>
 * <li><b>Horse Breaker:</b> for mounts ({@link #isMount}) the collision is {@link #MOUNT_HEIGHT} tall, the most the
 * collision code looks at, and a ridden mount won't take off near one (AbstractHorseMixin,
 * {@link ChevalDeFrise#refusesJump}). A mount that runs into it at {@link #CHARGE_SPEED} or more takes {@link #CHARGE_DAMAGE}
 * and throws its riders, who are stunned.</li>
 * </ul>
 */
public class ChevalDeFriseBlock extends HorizontalBlock {
	public static final float DAMAGE = 2.0f;
	public static final float CHARGE_DAMAGE = 6.0f;
	/** Blocks per tick: 4 blocks a second. */
	public static final double CHARGE_SPEED = 0.2;
	public static final int STUN_TICKS = 15;
	/** Collision height for mounts, in pixels: two blocks. */
	public static final int MOUNT_HEIGHT = 32;
	private static final VoxelShape OUTLINE = Block.box(0, 0, 0, 16, 16, 16);
	private static final VoxelShape COLLISION = Block.box(1, 0, 1, 15, 15, 15);
	private static final VoxelShape MOUNT_COLLISION = Block.box(1, 0, 1, 15, MOUNT_HEIGHT, 15);

	public ChevalDeFriseBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockItemUseContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	/** Horses, donkeys, mules, and anything carrying a rider. */
	public static boolean isMount(Entity entity) {
		return entity instanceof AbstractHorseEntity || entity.isVehicle();
	}

	@Override
	public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
		return OUTLINE;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
		Entity entity = context.getEntity();
		if (entity != null && isMount(entity)) {
			return MOUNT_COLLISION;
		}
		return COLLISION;
	}

	@Override
	public boolean isPathfindable(BlockState state, IBlockReader level, BlockPos pos, PathType type) {
		return false;
	}

	@Override
	public void entityInside(BlockState state, World level, BlockPos pos, Entity entity) {
		if (level.isClientSide || !(entity instanceof LivingEntity)) {
			return;
		}
		LivingEntity living = (LivingEntity) entity;
		if (isMount(entity) && Motion.horizontalSpeed(entity) >= CHARGE_SPEED) {
			if (living.hurt(ChevalDeFrise.DAMAGE, CHARGE_DAMAGE)) {
				for (Entity rider : entity.getPassengers()) {
					if (rider instanceof LivingEntity) {
						((LivingEntity) rider).addEffect(new EffectInstance(ModEffects.STUN.get(), STUN_TICKS));
					}
				}
				entity.ejectPassengers();
				level.playSound(null, pos, SoundEvents.PLAYER_ATTACK_CRIT, SoundCategory.BLOCKS, 1.0f, 0.7f);
			}
			return;
		}
		living.hurt(ChevalDeFrise.DAMAGE, DAMAGE);
	}

	/** Like caltrops and sweet berry bushes: something that hurts, to path around. Next to it: WalkNodeEvaluatorMixin. */
	@Override
	public net.minecraft.pathfinding.PathNodeType getAiPathNodeType(BlockState state, IBlockReader level, BlockPos pos,
			@javax.annotation.Nullable net.minecraft.entity.MobEntity mob) {
		return net.minecraft.pathfinding.PathNodeType.DAMAGE_OTHER;
	}
}
