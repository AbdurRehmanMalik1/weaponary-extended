package net.firstwemine1.weaponry.blowgun;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A flying blowgun dart. Like an arrow it sticks in blocks and can be picked up again, but it never crits, makes
 * no trail, and lands with a soft tap. Its damage is 2 at blowgun speeds (base damage times speed, rounded up),
 * plus its type's effect ({@link DartType#apply}).
 *
 * <p>Hush: a mob that wasn't already after the shooter doesn't turn on them when hit from {@link #HUSH_RANGE}
 * blocks or more: it doesn't know where the dart came from.
 */
public class Dart extends AbstractArrow {
	/** Base damage: at speed 2.0 to 2.6 this rounds up to 2. */
	public static final double BASE_DAMAGE = 0.76;
	public static final double HUSH_RANGE = 8.0;
	private static final EntityDataAccessor<Integer> DATA_TYPE = SynchedEntityData.defineId(Dart.class, EntityDataSerializers.INT);

	public Dart(EntityType<? extends Dart> type, Level level) {
		super(type, level);
		setBaseDamage(BASE_DAMAGE);
	}

	public Dart(Level level, LivingEntity owner, ItemStack dart, @Nullable ItemStack blowgun) {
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
		if (owner != null && target instanceof Mob && ((Mob) target).getTarget() != owner && target.distanceTo(owner) >= HUSH_RANGE) {
			Mob mob = (Mob) target;
			mob.setLastHurtByMob(null);
			mob.setLastHurtByPlayer(null);
		}
	}

	/** Vanilla only spawns its own entity types from the add-entity packet in this version. */
	@Override
	public net.minecraft.network.protocol.Packet<?> getAddEntityPacket() {
		return net.firstwemine1.weaponry.entity.SpawnPacket.create(this);
	}
}
