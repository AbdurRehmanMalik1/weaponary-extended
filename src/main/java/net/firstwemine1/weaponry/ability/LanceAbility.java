package net.firstwemine1.weaponry.ability;

import com.google.common.collect.ImmutableList;
import java.util.List;
import java.util.UUID;

import net.firstwemine1.weaponry.combat.Motion;
import net.firstwemine1.weaponry.item.WeaponAbility;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * Stiff Grip: no critical hits. Heavy Shaft: on foot, attack speed drops from 0.8 to 0.6. Couched Charge: a hit while riding a moving mount adds damage from
 * the mount's speed, knocks the target far back and off its own mount, and costs 3 durability
 * instead of 1 (real lances shattered).
 */
public class LanceAbility implements WeaponAbility {
	/** Blocks per tick; a walking horse is below this, a trotting one above. */
	private static final double CHARGE_SPEED = 0.2;
	/** Bonus damage per block-per-second of mount speed. */
	private static final float DAMAGE_PER_SPEED = 0.8f;
	private static final float MAX_BONUS = 15.0f;
	private static final int EXTRA_DURABILITY_COST = 2;
	static final UUID ON_FOOT_ID = UUID.fromString("5f0c2a8e-3b1d-4c7e-9a41-2d6b8e1f7c01");
	/** One speed step down on foot: 0.8 -> 0.6 attacks per second. */
	static final double ON_FOOT_SPEED_PENALTY = -0.2;

	@Override
	public List<String> description() {
		return ImmutableList.of(
				"Stiff Grip: no critical hits",
				"Heavy Shaft: slower attacks on foot (0.6 per second instead of 0.8)",
				"Couched Charge (mounted hit): bonus damage from speed, heavy knockback, dismounts the target");
	}

	@Override
	public boolean allowsCrits() {
		return false;
	}

	@Override
	public float attackDamageBonus(WeaponItem weapon, LivingEntity attacker, Entity target, float damage) {
		double speed = chargeSpeed(attacker);
		if (speed < CHARGE_SPEED) {
			return 0;
		}
		float blocksPerSecond = (float) speed * 20.0f;
		return Math.min(MAX_BONUS, blocksPerSecond * DAMAGE_PER_SPEED) * weapon.abilityStrength();
	}

	@Override
	public void onHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		double speed = chargeSpeed(attacker);
		if (speed < CHARGE_SPEED) {
			return;
		}
		target.stopRiding();
		Abilities.knockbackFrom(target, attacker, 1.0 + speed * 3.0);
		target.level.playSound(null, target.getX(), target.getY(), target.getZ(),
				SoundEvents.PLAYER_ATTACK_KNOCKBACK, attacker.getSoundSource(), 1.2f, 0.6f);
		if (target.level instanceof ServerLevel) {
			((ServerLevel) target.level).sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(), 16, 0.4, 0.4, 0.4, 0.4);
		}
		// postHurtEnemy takes the usual 1 afterwards.
		stack.hurtAndBreak(EXTRA_DURABILITY_COST, attacker, entity -> entity.broadcastBreakEvent(EquipmentSlot.MAINHAND));
	}

	/**
	 * Heavy Shaft, every server tick: a player holding a lance on foot gets a transient attack-speed
	 * penalty, removed as soon as they mount or switch items. Attack speed syncs to the client, so its
	 * attack indicator matches.
	 */
	static void tick(ServerPlayer player) {
		AttributeInstance speed = player.getAttribute(Attributes.ATTACK_SPEED);
		if (speed == null) {
			return;
		}
		boolean onFoot = WeaponItem.abilityOf(player.getMainHandItem()) instanceof LanceAbility
				&& !player.isPassenger();
		if (onFoot == (speed.getModifier(ON_FOOT_ID) != null)) {
			return;
		}
		if (onFoot) {
			speed.addTransientModifier(new AttributeModifier(ON_FOOT_ID, "weaponry:lance_on_foot", ON_FOOT_SPEED_PENALTY, AttributeModifier.Operation.ADDITION));
		} else {
			speed.removeModifier(ON_FOOT_ID);
		}
	}

	/** Mount speed in blocks per tick, or 0 on foot. */
	private static double chargeSpeed(LivingEntity attacker) {
		if (!attacker.isPassenger() || attacker.level.isClientSide()) {
			return 0;
		}
		return Motion.horizontalSpeed(attacker.getRootVehicle());
	}
}
