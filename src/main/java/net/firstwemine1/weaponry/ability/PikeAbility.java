package net.firstwemine1.weaponry.ability;

import com.google.common.collect.ImmutableList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import net.firstwemine1.weaponry.combat.Motion;
import net.firstwemine1.weaponry.item.WeaponAbility;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.ModifiableAttributeInstance;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

/**
 * Reach 5 (from stats). Too close: half damage against targets under 1.5 blocks away.
 * Brace: while sneaking and standing still, hits on targets charging at you (on foot or mounted)
 * do double damage and knock riders off their mounts. After 0.25 s standing still while sneaking, the
 * pike is planted: movement and jumping are locked until the player stops sneaking, switches items
 * or mounts.
 */
public class PikeAbility implements WeaponAbility {
	private static final double TOO_CLOSE = 1.5;
	private static final float TOO_CLOSE_MULTIPLIER = 0.5f;
	private static final float BRACE_MULTIPLIER = 2.0f;
	/** Blocks per tick. Brace counts as "standing still" below this. */
	private static final double STILL_SPEED = 0.03;
	/** Blocks per tick toward the braced player (2 blocks per second, a brisk mob walk). */
	private static final double CHARGE_SPEED = 0.1;
	/** Ticks of sneaking still before the pike is planted. */
	static final int BRACE_DELAY = 5;
	static final UUID BRACE_ID = UUID.fromString("7a3e91c4-0d52-4f8b-b6e3-1c9d4a2f8e02");
	private static final Map<ServerPlayerEntity, Integer> STILL_TICKS = new WeakHashMap<>();

	@Override
	public List<String> description() {
		return ImmutableList.of(
				"Too Close: half damage against targets under 1.5 blocks away",
				"Brace (sneak still): plants the pike, so you can't move or jump until you stop sneaking; charging targets take double damage and are dismounted");
	}

	@Override
	public float attackDamageBonus(WeaponItem weapon, LivingEntity attacker, Entity target, float damage) {
		float multiplier = 1.0f;
		if (attacker.distanceTo(target) < TOO_CLOSE) {
			multiplier *= TOO_CLOSE_MULTIPLIER;
		}
		if (bracedAgainst(attacker, target)) {
			multiplier *= 1.0f + (BRACE_MULTIPLIER - 1.0f) * weapon.abilityStrength();
		}
		return damage * (multiplier - 1.0f);
	}

	@Override
	public void onHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (!bracedAgainst(attacker, target)) {
			return;
		}
		target.stopRiding();
		target.level.playSound(null, target.getX(), target.getY(), target.getZ(),
				SoundEvents.PLAYER_ATTACK_KNOCKBACK, attacker.getSoundSource(), 1.0f, 0.7f);
		if (target.level instanceof ServerWorld) {
			((ServerWorld) target.level).sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(), 12, 0.3, 0.3, 0.3, 0.3);
		}
	}

	/**
	 * Brace lock, every server tick. Movement speed is a synced attribute, and the client moves the
	 * player with it, so zeroing it on the server roots the player. There is no jump attribute in this
	 * version: {@code Abilities} cancels the jump (LivingJumpEvent) while the brace modifier is on.
	 */
	static void tick(ServerPlayerEntity player) {
		boolean canBrace = WeaponItem.abilityOf(player.getMainHandItem()) instanceof PikeAbility
				&& player.isShiftKeyDown()
				&& !player.isPassenger()
				&& !player.isSpectator()
				&& !player.abilities.flying
				&& player.isAlive();
		if (!canBrace) {
			STILL_TICKS.remove(player);
			setBraced(player, false);
			return;
		}
		if (isBraced(player)) {
			return;
		}
		if (!player.isOnGround() || Motion.horizontalSpeed(player) >= STILL_SPEED) {
			STILL_TICKS.remove(player);
			return;
		}
		if (STILL_TICKS.merge(player, 1, Integer::sum) >= BRACE_DELAY) {
			STILL_TICKS.remove(player);
			setBraced(player, true);
			player.level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.ARMOR_EQUIP_IRON, SoundCategory.PLAYERS, 0.6f, 0.8f);
		}
	}

	public static boolean isBraced(PlayerEntity player) {
		ModifiableAttributeInstance movement = player.getAttribute(Attributes.MOVEMENT_SPEED);
		return movement != null && movement.getModifier(BRACE_ID) != null;
	}

	private static void setBraced(PlayerEntity player, boolean braced) {
		if (braced == isBraced(player)) {
			return;
		}
		ModifiableAttributeInstance movement = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (movement == null) {
			return;
		}
		if (braced) {
			movement.addTransientModifier(new AttributeModifier(BRACE_ID, "weaponry:pike_brace", -1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
		} else {
			movement.removeModifier(BRACE_ID);
		}
	}

	/** Same answer in the damage hook and in onHit: both run in the same tick, before anything moves. */
	private static boolean bracedAgainst(LivingEntity attacker, Entity target) {
		return attacker instanceof PlayerEntity
				&& !attacker.level.isClientSide()
				&& attacker.isShiftKeyDown()
				&& !attacker.isPassenger()
				&& Motion.horizontalSpeed(attacker) < STILL_SPEED
				&& Motion.closingSpeed(target, attacker) >= CHARGE_SPEED;
	}
}
