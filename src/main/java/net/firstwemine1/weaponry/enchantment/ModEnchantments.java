package net.firstwemine1.weaponry.enchantment;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.combat.AttackContext;
import net.firstwemine1.weaponry.effect.BleedEffect;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.firstwemine1.weaponry.enchantment.WeaponEnchantment.Group;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.firstwemine1.weaponry.item.WeaponType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantment.Rarity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * The mod's enchantments and what they do. The melee ones go on anything that takes Smite, so also on vanilla's and
 * other mods' weapons.
 *
 * <p>They don't use {@code Enchantment.doPostAttack}: this version calls it twice per hit for a player's main hand,
 * for the off hand and armor too, and after an arrow hits. {@link #afterHit} runs once, for the weapon that hit: from
 * {@code EnchantedAttackMixin}, {@code EnchantedMobAttackMixin}, thrown weapons and the rapier's Thrust. Like this
 * version's vanilla sweep, sweeps don't trigger them. Longline and Quick Reel are read by {@code RopeDart} itself.
 */
public final class ModEnchantments {
	private static final float CHANCE_PER_LEVEL = 0.15f;
	private static final float EXECUTIONER_DAMAGE = 1.25f;
	private static final float EXECUTIONER_HEALTH = 0.5f;

	private static final Map<String, Enchantment> ALL = new LinkedHashMap<>();
	private static final Predicate<ItemStack> MELEE = stack -> Enchantments.SMITE.canEnchant(stack);
	private static final Predicate<ItemStack> ROPE_DART = stack -> WeaponItem.is(stack, WeaponType.ROPE_DART);

	/** Full-charge hits have a chance to cause one stack of Bleed. */
	public static final Enchantment SERRATION = rare("serration", Group.NONE, MELEE);
	/** Full-charge hits have a chance to poison. */
	public static final Enchantment VENOM = rare("venom", Group.NONE, MELEE);
	/** Full-charge hits have a chance to slow. */
	public static final Enchantment CHILL = rare("chill", Group.SLOWING, MELEE);
	/** Full-charge hits have a chance to Daze. */
	public static final Enchantment CONCUSSION = rare("concussion", Group.SLOWING, MELEE);
	/** More damage to targets below half health. */
	public static final Enchantment EXECUTIONER = add("executioner",
			new WeaponEnchantment(Rarity.UNCOMMON, 5, 5, 8, 25, 8, Group.DAMAGE, MELEE));
	/** Heals on a kill. */
	public static final Enchantment SIPHON = rare("siphon", Group.KILL_REWARD, MELEE);
	/** Speed on a kill. */
	public static final Enchantment RUSH = rare("rush", Group.KILL_REWARD, MELEE);
	/** Rope dart: a longer rope. */
	public static final Enchantment LONGLINE = add("longline",
			new WeaponEnchantment(Rarity.UNCOMMON, 3, 12, 7, 50, 0, Group.NONE, ROPE_DART));
	/** Rope dart: faster dragging, climbing and lowering. */
	public static final Enchantment QUICK_REEL = rare("quick_reel", Group.NONE, ROPE_DART);

	private ModEnchantments() {
	}

	private static Enchantment rare(String name, Group group, Predicate<ItemStack> items) {
		return add(name, new WeaponEnchantment(Rarity.RARE, 3, 15, 9, 65, 9, group, items));
	}

	private static Enchantment add(String name, Enchantment enchantment) {
		ALL.put(name, enchantment);
		return enchantment;
	}

	public static void register() {
		ALL.forEach((name, enchantment) -> Registry.register(BuiltInRegistries.ENCHANTMENT, Weaponry.id(name), enchantment));
	}

	/** The level of {@code enchantment} on {@code stack}, 0 without it. */
	public static int level(ItemStack stack, Enchantment enchantment) {
		return EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
	}

	/**
	 * Whether the enchanting table may offer {@code enchantment} on {@code stack}, which its category already allows:
	 * the mod's own only on the mod's weapons and on books, and Sweeping Edge only on weapons that sweep.
	 */
	public static boolean offeredAtTable(Enchantment enchantment, ItemStack stack) {
		if (stack.getItem() == Items.BOOK) {
			return true;
		}
		if (enchantment instanceof WeaponEnchantment) {
			return stack.getItem() instanceof WeaponItem && enchantment.canEnchant(stack);
		}
		return !uselessSweepingEdge(enchantment, stack);
	}

	/** Sweeping Edge comes with the sword enchantments, but does nothing on a weapon that never sweeps. */
	public static boolean uselessSweepingEdge(Enchantment enchantment, ItemStack stack) {
		return enchantment == Enchantments.SWEEPING_EDGE && stack.getItem() instanceof WeaponItem && !((WeaponItem) stack.getItem()).type().sweeps();
	}

	/** Executioner: the extra damage a hit with {@code weapon} does to {@code target}, which vanilla's own hook can't see. */
	public static float damageBonus(ItemStack weapon, Entity target) {
		int level = level(weapon, EXECUTIONER);
		if (level == 0 || !(target instanceof LivingEntity)) {
			return 0;
		}
		LivingEntity living = (LivingEntity) target;
		return living.getHealth() < living.getMaxHealth() * EXECUTIONER_HEALTH ? EXECUTIONER_DAMAGE * level : 0;
	}

	/** A hit with {@code weapon} did damage. Call it once per hit. */
	public static void afterHit(ItemStack weapon, LivingEntity attacker, Entity hit) {
		if (attacker.level().isClientSide() || !(hit instanceof LivingEntity)) {
			return;
		}
		LivingEntity target = (LivingEntity) hit;
		if (AttackContext.fullCharge(attacker)) {
			if (rolls(weapon, SERRATION, attacker)) {
				BleedEffect.applySingle(target, attacker, 80);
			}
			if (rolls(weapon, VENOM, attacker)) {
				target.addEffect(new MobEffectInstance(MobEffects.POISON, 100), attacker);
			}
			if (rolls(weapon, CHILL, attacker)) {
				target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40), attacker);
			}
			if (rolls(weapon, CONCUSSION, attacker)) {
				target.addEffect(new MobEffectInstance(ModEffects.DAZE, 40), attacker);
			}
		}
		// deathTime tells a kill made this tick from a body that is still falling over.
		if (target.isDeadOrDying() && target.deathTime == 0 && !(target instanceof ArmorStand)) {
			int siphon = level(weapon, SIPHON);
			if (siphon > 0) {
				attacker.heal(siphon);
			}
			int rush = level(weapon, RUSH);
			if (rush > 0) {
				attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40 * rush), attacker);
			}
		}
	}

	private static boolean rolls(ItemStack weapon, Enchantment enchantment, LivingEntity attacker) {
		int level = level(weapon, enchantment);
		return level > 0 && attacker.getRandom().nextFloat() < CHANCE_PER_LEVEL * level;
	}
}
