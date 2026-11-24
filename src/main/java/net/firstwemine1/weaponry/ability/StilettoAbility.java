package net.firstwemine1.weaponry.ability;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.firstwemine1.weaponry.effect.ModEffects;
import net.firstwemine1.weaponry.item.WeaponAbility;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.firstwemine1.weaponry.item.WeaponType;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.util.DamageSource;
import net.minecraft.potion.EffectInstance;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.UseAction;
import net.minecraft.world.World;
import net.minecraft.util.math.vector.Vector3d;

/**
 * The stiletto, a thin parrying dagger: weak in a fight (see {@link WeaponType#STILETTO}), made for the off hand.
 *
 * <p>Catch Blade: use for a 0.3 s parry, tighter than the sabre's Riposte. A frontal melee hit caught in it is
 * cancelled, the attacker is staggered (players get Stagger for 1 s; mobs are knocked back), and your next melee
 * hit within 2 s ignores all of the target's armor, whichever hand or weapon lands it. 1 durability per catch,
 * 1.5 s cooldown. It works from either hand; from the off hand it needs a main hand that doesn't use the click
 * itself, as vanilla tries the main hand first.
 */
public class StilettoAbility implements WeaponAbility {
	public static final int PARRY_TICKS = 6;
	public static final int COOLDOWN = 30;
	/** How long after a catch the next hit ignores armor, ticks. */
	public static final int OPENING = 40;
	public static final int STAGGER_TICKS = 20;
	private static final double MOB_KNOCKBACK = 0.6;

	/** Server-side: game time until which a player's next melee hit ignores armor. */
	private static final Map<PlayerEntity, Long> OPENING_UNTIL = new WeakHashMap<>();

	@Override
	public List<String> description() {
		return com.google.common.collect.ImmutableList.of(
				"Catch Blade (use): a quick 0.3 s parry. A caught melee hit is cancelled and staggers the attacker, and your next hit within 2 s ignores all armor");
	}

	@Override
	public ActionResult<ItemStack> onUse(World level, PlayerEntity player, Hand hand) {
		player.startUsingItem(hand);
		return ActionResult.consume(player.getItemInHand(hand));
	}

	@Override
	public UseAction useAnimation() {
		return UseAction.BLOCK;
	}

	@Override
	public int useDuration() {
		return PARRY_TICKS;
	}

	@Override
	public void onReleaseUsing(ItemStack stack, World level, LivingEntity user, int remainingTicks) {
		endParry(user);
	}

	@Override
	public void onFinishUsing(ItemStack stack, World level, LivingEntity user) {
		endParry(user);
	}

	private static void endParry(LivingEntity user) {
		if (user instanceof PlayerEntity) {
			PlayerEntity player = (PlayerEntity) user;
			Abilities.cooldown(player, WeaponType.STILETTO, COOLDOWN);
		}
	}

	/** Whether this player's next melee hit ignores armor; using it up. Server-side. */
	public static boolean consumeOpening(PlayerEntity player) {
		Long until = OPENING_UNTIL.remove(player);
		return until != null && player.level.getGameTime() <= until;
	}

	/** Whether this player has an opening right now, without using it up. */
	public static boolean hasOpening(PlayerEntity player) {
		Long until = OPENING_UNTIL.get(player);
		return until != null && player.level.getGameTime() <= until;
	}

	/** {@code ServerLivingEntityEvents.ALLOW_DAMAGE}: a player catching with the stiletto turns aside a frontal melee hit. */
	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof PlayerEntity) || !((PlayerEntity) entity).isUsingItem() || !WeaponItem.is(((PlayerEntity) entity).getUseItem(), WeaponType.STILETTO)) {
			return true;
		}
		PlayerEntity player = (PlayerEntity) entity;
		// Melee only: the attacker itself is the direct source (no arrows, tridents or explosions).
		if (!(source.getDirectEntity() instanceof LivingEntity) || source.getEntity() != source.getDirectEntity()
				|| source.isBypassArmor()) {
			return true;
		}
		LivingEntity attacker = (LivingEntity) source.getDirectEntity();
		Vector3d toAttacker = attacker.position().subtract(player.position()).multiply(1, 0, 1);
		Vector3d facing = player.getViewVector(1.0f).multiply(1, 0, 1);
		if (toAttacker.dot(facing) <= 0) {
			return true;
		}

		ItemStack stiletto = player.getUseItem();
		EquipmentSlotType slot = player.getUsedItemHand() == Hand.MAIN_HAND ? EquipmentSlotType.MAINHAND : EquipmentSlotType.OFFHAND;
		player.stopUsingItem();
		Abilities.cooldown(player, WeaponType.STILETTO, COOLDOWN);
		stiletto.hurtAndBreak(1, player, broken -> broken.broadcastBreakEvent(slot));
		OPENING_UNTIL.put(player, player.level.getGameTime() + OPENING);
		if (attacker instanceof PlayerEntity) {
			attacker.addEffect(new EffectInstance(ModEffects.STAGGER.get(), STAGGER_TICKS));
		} else {
			attacker.knockback((float) MOB_KNOCKBACK, player.getX() - attacker.getX(), player.getZ() - attacker.getZ());
		}
		player.level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.SHIELD_BLOCK, SoundCategory.PLAYERS, 1.0f, 1.9f);
		if (player.level instanceof ServerWorld) {
			ServerWorld level = (ServerWorld) player.level;
			Vector3d spark = player.getEyePosition(1.0f).add(player.getViewVector(1.0f).scale(0.8));
			level.sendParticles(ParticleTypes.CRIT, spark.x, spark.y - 0.3, spark.z, 8, 0.2, 0.2, 0.2, 0.2);
		}
		return false;
	}
}
