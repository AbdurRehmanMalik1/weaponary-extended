package net.firstwemine1.weaponry.caltrops;

import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.EntityRayTraceResult;

/**
 * A thrown caltrop. Where it lands it becomes a caltrops patch: on the block it hit, or, if it hit a wall or an
 * entity, on the ground below that point. If there's nowhere to put it, it drops as an item.
 */
public class ThrownCaltrops extends ProjectileItemEntity {
	/** How far down from where it landed to look for ground. */
	private static final int DROP = 4;

	public ThrownCaltrops(EntityType<? extends ThrownCaltrops> type, World level) {
		super(type, level);
	}

	public ThrownCaltrops(World level, LivingEntity owner) {
		super(Caltrops.THROWN, owner, level);
	}

	@Override
	protected Item getDefaultItem() {
		return Caltrops.ITEM;
	}

	@Override
	protected void onHitBlock(BlockRayTraceResult hit) {
		super.onHitBlock(hit);
		land(hit.getBlockPos().relative(hit.getDirection()));
	}

	@Override
	protected void onHitEntity(EntityRayTraceResult hit) {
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
	public net.minecraft.network.IPacket<?> getAddEntityPacket() {
		return net.minecraftforge.fml.network.NetworkHooks.getEntitySpawningPacket(this);
	}
}
