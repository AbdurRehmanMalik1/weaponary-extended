package net.firstwemine1.weaponry.item;

import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;

/**
 * The material tiers every weapon comes in. Damage bonus, enchantability, repair item and base
 * durability all come from the matching vanilla {@link Tiers}, so weapons track vanilla balance.
 *
 * <p>{@link #abilityStrength()} is the gold "material twist" from the design sheet: gold weapons
 * have weaker durability but stronger abilities. The other twists (wooden armor crush, stone
 * knockback, diamond throw damage) live in the abilities that use them.
 *
 * <p>To add a tier: add a constant here, a texture per weapon under {@code textures/item/}, and a
 * crafting or smithing entry in the recipe provider.
 */
public enum WeaponMaterial {
	WOODEN("wooden", "Wooden", Tiers.WOOD),
	STONE("stone", "Stone", Tiers.STONE),
	IRON("iron", "Iron", Tiers.IRON),
	GOLDEN("golden", "Golden", Tiers.GOLD),
	DIAMOND("diamond", "Diamond", Tiers.DIAMOND),
	/** Smithed from the diamond version, like vanilla; fire-resistant (see {@link #fireResistant()}). */
	NETHERITE("netherite", "Netherite", Tiers.NETHERITE);

	private final String id;
	private final String displayName;
	private final Tier tier;

	WeaponMaterial(String id, String displayName, Tier tier) {
		this.id = id;
		this.displayName = displayName;
		this.tier = tier;
	}

	public String id() {
		return id;
	}

	public String displayName() {
		return displayName;
	}

	public Tier tier() {
		return tier;
	}

	/** Netherite weapons float in lava and don't burn, like vanilla's. */
	public boolean fireResistant() {
		return this == NETHERITE;
	}

	/** Multiplier for ability numbers (bonus damage, effect durations, chances, pull strength). */
	public float abilityStrength() {
		return this == GOLDEN ? 1.5f : 1.0f;
	}
}
