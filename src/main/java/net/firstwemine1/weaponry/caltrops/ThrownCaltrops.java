package net.firstwemine1.weaponry.caltrops;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * A thrown caltrop. Where it lands it becomes a caltrops patch: on the block it hit, or, if it hit a wall or an
 * entity, on the ground below that point. If there's nowhere to put it, it drops as an item.
 */
public class ThrownCaltrops extends ThrowableItemProjectile {
	/** How far down from where it landed to look for ground. */
	private static final int DROP = 4;

	public ThrownCaltrops(EntityType<? extends ThrownCaltrops> type, Level level) {
		super(type, level);
	}

	public ThrownCaltrops(Level level, LivingEntity owner, ItemStack stack) {
		super(Caltrops.THROWN, owner, level, stack);
	}

	@Override
	protected Item getDefaultItem() {
		return Caltrops.ITEM;
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		land(hit.getBlockPos().relative(hit.getDirection()));
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		land(hit.getEntity().blockPosition());
	}

	private void land(BlockPos start) {
		if (level().isClientSide() || isRemoved()) {
			return;
		}
		BlockPos pos = start;
		for (int i = 0; i < DROP; i++) {
			if (Caltrops.canPlace(level(), pos)) {
				Caltrops.place(level(), pos);
				discard();
				return;
			}
			if (!level().getBlockState(pos).canBeReplaced()) {
				break;
			}
			pos = pos.below();
		}
		if (level() instanceof net.minecraft.server.level.ServerLevel server) {
			spawnAtLocation(server, new ItemStack(Caltrops.ITEM));
		}
		discard();
	}
}
