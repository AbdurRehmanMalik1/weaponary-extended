package net.firstwemine1.weaponry.enchantment;

import java.util.function.Predicate;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.DamageEnchantment;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * One of the mod's enchantments: its levels, costs, items and what it can't be combined with. What it does is in
 * {@link ModEnchantments}. Found at the enchanting table and in loot, not sold by librarians.
 */
public class WeaponEnchantment extends Enchantment {
	/** Enchantments of one group exclude each other. */
	enum Group {
		NONE, DAMAGE, SLOWING, KILL_REWARD
	}

	private final int maxLevel;
	private final int minCost;
	private final int minCostPerLevel;
	private final int maxCost;
	private final int maxCostPerLevel;
	private final Group group;
	private final Predicate<ItemStack> items;

	/** The costs are for level I, plus an amount for each level above it. */
	WeaponEnchantment(Rarity rarity, int maxLevel, int minCost, int minCostPerLevel, int maxCost, int maxCostPerLevel,
			Group group, Predicate<ItemStack> items) {
		super(rarity, EnchantmentCategory.WEAPON, new EquipmentSlot[] {EquipmentSlot.MAINHAND});
		this.maxLevel = maxLevel;
		this.minCost = minCost;
		this.minCostPerLevel = minCostPerLevel;
		this.maxCost = maxCost;
		this.maxCostPerLevel = maxCostPerLevel;
		this.group = group;
		this.items = items;
	}

	@Override
	public int getMaxLevel() {
		return maxLevel;
	}

	@Override
	public int getMinCost(int level) {
		return minCost + minCostPerLevel * (level - 1);
	}

	@Override
	public int getMaxCost(int level) {
		return maxCost + maxCostPerLevel * (level - 1);
	}

	/** Anvil, {@code /enchant} and random loot. The table is pickier: see {@link ModEnchantments#offeredAtTable}. */
	@Override
	public boolean canEnchant(ItemStack stack) {
		return items.test(stack);
	}

	@Override
	protected boolean checkCompatibility(Enchantment other) {
		boolean sameGroup = other instanceof WeaponEnchantment && ((WeaponEnchantment) other).group == group && group != Group.NONE;
		boolean otherDamage = group == Group.DAMAGE && other instanceof DamageEnchantment;
		return super.checkCompatibility(other) && !sameGroup && !otherDamage;
	}

	@Override
	public boolean isTradeable() {
		return false;
	}
}
