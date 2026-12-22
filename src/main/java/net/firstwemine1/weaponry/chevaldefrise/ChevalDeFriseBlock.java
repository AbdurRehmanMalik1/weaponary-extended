package net.firstwemine1.weaponry.chevaldefrise;

import net.firstwemine1.weaponry.combat.Motion;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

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
public class ChevalDeFriseBlock extends HorizontalDirectionalBlock {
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
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	/** Horses, donkeys, mules, camels, and anything carrying a rider. */
	public static boolean isMount(Entity entity) {
		return entity instanceof AbstractHorse || entity instanceof Camel || entity.isVehicle();
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return OUTLINE;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (context instanceof EntityCollisionContext entityContext && entityContext.getEntity() != null
				&& isMount(entityContext.getEntity())) {
			return MOUNT_COLLISION;
		}
		return COLLISION;
	}

	@Override
	public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
		return false;
	}

	@Override
	public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
		if (level.isClientSide || !(entity instanceof LivingEntity living)) {
			return;
		}
		if (isMount(entity) && Motion.horizontalSpeed(entity) >= CHARGE_SPEED) {
			if (living.hurt(new net.minecraft.world.damagesource.DamageSource(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(ChevalDeFrise.DAMAGE)), CHARGE_DAMAGE)) {
				for (Entity rider : entity.getPassengers()) {
					if (rider instanceof LivingEntity thrown) {
						thrown.addEffect(new MobEffectInstance(ModEffects.STUN.get(), STUN_TICKS));
					}
				}
				entity.ejectPassengers();
				level.playSound(null, pos, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.BLOCKS, 1.0f, 0.7f);
			}
			return;
		}
		living.hurt(new net.minecraft.world.damagesource.DamageSource(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(ChevalDeFrise.DAMAGE)), DAMAGE);
	}

	/** Like caltrops and sweet berry bushes: something that hurts, to path around. */
	@Override
	public net.minecraft.world.level.pathfinder.BlockPathTypes getBlockPathType(BlockState state, BlockGetter level, BlockPos pos,
			@org.jetbrains.annotations.Nullable net.minecraft.world.entity.Mob mob) {
		return net.minecraft.world.level.pathfinder.BlockPathTypes.DAMAGE_OTHER;
	}

	/** Next to it is risky too. */
	@Override
	public net.minecraft.world.level.pathfinder.BlockPathTypes getAdjacentBlockPathType(BlockState state, BlockGetter level, BlockPos pos,
			@org.jetbrains.annotations.Nullable net.minecraft.world.entity.Mob mob, net.minecraft.world.level.pathfinder.BlockPathTypes originalType) {
		return net.minecraft.world.level.pathfinder.BlockPathTypes.DANGER_OTHER;
	}
}
