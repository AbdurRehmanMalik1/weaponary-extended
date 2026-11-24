package net.firstwemine1.weaponry.blowgun;

import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.projectile.AbstractArrowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import javax.annotation.Nullable;

/**
 * A flying blowgun dart. Like an arrow it sticks in blocks and can be picked up again, but it never crits, makes
 * no trail, and lands with a soft tap. Its damage is 2 at blowgun speeds (base damage times speed, rounded up),
 * plus its type's effect ({@link DartType#apply}).
 *
 * <p>Hush: a mob that wasn't already after the shooter doesn't turn on them when hit from {@link #HUSH_RANGE}
 * blocks or more: it doesn't know where the dart came from.
 */
public class Dart extends AbstractArrowEntity {
	/** Base damage: at speed 2.0 to 2.6 this rounds up to 2. */
	public static final double BASE_DAMAGE = 0.76;
	public static final double HUSH_RANGE = 8.0;
	private static final DataParameter<Integer> DATA_TYPE = EntityDataManager.defineId(Dart.class, DataSerializers.INT);

	public Dart(EntityType<? extends Dart> type, World level) {
		super(type, level);
		setBaseDamage(BASE_DAMAGE);
	}

	public Dart(World level, LivingEntity owner, ItemStack dart, @Nullable ItemStack blowgun) {
		super(Blowgun.DART, owner, level);
		setBaseDamage(BASE_DAMAGE);
		if (dart.getItem() instanceof DartItem) {
			DartItem item = (DartItem) dart.getItem();
			entityData.set(DATA_TYPE, item.type().ordinal());
		}
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_TYPE, DartType.BAMBOO.ordinal());
	}

	public DartType dartType() {
		return DartType.values()[entityData.get(DATA_TYPE)];
	}

	@Override
	public void setCritArrow(boolean crit) {
		super.setCritArrow(false);
	}

	@Override
	/** Picked back up as the dart it was. */
	protected ItemStack getPickupItem() {
		return new ItemStack(Blowgun.dart(dartType()));
	}

	@Override
	protected SoundEvent getDefaultHitGroundSoundEvent() {
		return SoundEvents.BAMBOO_HIT;
	}

	@Override
	protected void doPostHurtEffects(LivingEntity target) {
		super.doPostHurtEffects(target);
		LivingEntity owner = getOwner() instanceof LivingEntity ? (LivingEntity) getOwner() : null;
		dartType().apply(target, owner);
		if (owner != null && target instanceof MobEntity && ((MobEntity) target).getTarget() != owner && target.distanceTo(owner) >= HUSH_RANGE) {
			MobEntity mob = (MobEntity) target;
			mob.setLastHurtByMob(null);
			mob.setLastHurtByPlayer(null);
		}
	}

	/** Vanilla only spawns its own entity types from the add-entity packet in this version. */
	@Override
	public net.minecraft.network.IPacket<?> getAddEntityPacket() {
		return net.minecraftforge.fml.network.NetworkHooks.getEntitySpawningPacket(this);
	}
}
