package net.firstwemine1.weaponry.ability;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.combat.Motion;
import net.firstwemine1.weaponry.item.WeaponAbility;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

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
	static final ResourceLocation BRACE_ID = Weaponry.id("pike_brace");
	private static final Map<ServerPlayer, Integer> STILL_TICKS = new WeakHashMap<>();

	@Override
	public List<String> description() {
		return List.of(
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
		target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
				SoundEvents.PLAYER_ATTACK_KNOCKBACK, attacker.getSoundSource(), 1.0f, 0.7f);
		if (target.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(), 12, 0.3, 0.3, 0.3, 0.3);
		}
	}

	/**
	 * Brace lock, every server tick. Movement speed and jump strength are synced attributes, and the
	 * client moves the player with them, so zeroing them on the server roots the player.
	 */
	static void tick(ServerPlayer player) {
		boolean canBrace = WeaponItem.abilityOf(player.getMainHandItem()) instanceof PikeAbility
				&& player.isShiftKeyDown()
				&& !player.isPassenger()
				&& !player.isSpectator()
				&& !player.getAbilities().flying
				&& player.isAlive();
		if (!canBrace) {
			STILL_TICKS.remove(player);
			setBraced(player, false);
			return;
		}
		if (isBraced(player)) {
			return;
		}
		if (!player.onGround() || Motion.horizontalSpeed(player) >= STILL_SPEED) {
			STILL_TICKS.remove(player);
			return;
		}
		if (STILL_TICKS.merge(player, 1, Integer::sum) >= BRACE_DELAY) {
			STILL_TICKS.remove(player);
			setBraced(player, true);
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6f, 0.8f);
		}
	}

	static boolean isBraced(Player player) {
		AttributeInstance movement = player.getAttribute(Attributes.MOVEMENT_SPEED);
		return movement != null && movement.hasModifier(BRACE_ID);
	}

	private static void setBraced(Player player, boolean braced) {
		if (braced == isBraced(player)) {
			return;
		}
		for (AttributeInstance attribute : new AttributeInstance[] {
				player.getAttribute(Attributes.MOVEMENT_SPEED), player.getAttribute(Attributes.JUMP_STRENGTH) }) {
			if (attribute == null) {
				continue;
			}
			if (braced) {
				attribute.addTransientModifier(new AttributeModifier(BRACE_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			} else {
				attribute.removeModifier(BRACE_ID);
			}
		}
	}

	/** Same answer in the damage hook and in onHit: both run in the same tick, before anything moves. */
	private static boolean bracedAgainst(LivingEntity attacker, Entity target) {
		return attacker instanceof Player player
				&& !player.level().isClientSide()
				&& player.isShiftKeyDown()
				&& !player.isPassenger()
				&& Motion.horizontalSpeed(player) < STILL_SPEED
				&& Motion.closingSpeed(target, player) >= CHARGE_SPEED;
	}
}
