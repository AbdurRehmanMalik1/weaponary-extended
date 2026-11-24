package net.firstwemine1.weaponry.caltrops;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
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

	public ThrownCaltrops(Level level, LivingEntity owner) {
		super(Caltrops.THROWN, owner, level);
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
		if (level.isClientSide || removed) {
			return;
		}
		BlockPos pos = start;
		for (int i = 0; i < DROP; i++) {
			if (Caltrops.canPlace(level, pos)) {
				Caltrops.place(level, pos);
				remove();
				return;
			}
			if (!level.getBlockState(pos).getMaterial().isReplaceable()) {
				break;
			}
			pos = pos.below();
		}
		spawnAtLocation(new ItemStack(Caltrops.ITEM));
		remove();
	}

	/** Vanilla only spawns its own entity types from the add-entity packet in this version. */
	@Override
	public net.minecraft.network.protocol.Packet<?> getAddEntityPacket() {
		return net.firstwemine1.weaponry.entity.SpawnPacket.create(this);
	}
}
