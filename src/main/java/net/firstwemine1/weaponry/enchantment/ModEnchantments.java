package net.firstwemine1.weaponry.enchantment;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The mod's enchantments. Levels, costs, chances and which items take them are data
 * ({@code data/weaponry/enchantment/*.json}); this class has their keys and registers the few effect and condition
 * types vanilla has no equivalent for. Longline and Quick Reel are read by {@code RopeDart} itself.
 */
public final class ModEnchantments {
	public static final ResourceKey<Enchantment> SERRATION = key("serration");
	public static final ResourceKey<Enchantment> VENOM = key("venom");
	public static final ResourceKey<Enchantment> CHILL = key("chill");
	public static final ResourceKey<Enchantment> CONCUSSION = key("concussion");
	public static final ResourceKey<Enchantment> EXECUTIONER = key("executioner");
	public static final ResourceKey<Enchantment> SIPHON = key("siphon");
	public static final ResourceKey<Enchantment> RUSH = key("rush");
	public static final ResourceKey<Enchantment> LONGLINE = key("longline");
	public static final ResourceKey<Enchantment> QUICK_REEL = key("quick_reel");

	/** Every weapon that can take the melee enchantments: whatever takes Smite, from any mod. Packs can add more. */
	public static final TagKey<Item> MELEE_ENCHANTABLE = itemTag("enchantable/melee");
	/** The weapons the enchanting table offers them on: this mod's. Others need a book, like Sharpness on an axe. */
	public static final TagKey<Item> TABLE_ENCHANTABLE = itemTag("enchantable/table");
	public static final TagKey<Item> ROPE_DART_ENCHANTABLE = itemTag("enchantable/rope_dart");

	public static final LootItemConditionType FULL_CHARGE = new LootItemConditionType(FullChargeCondition.CODEC);
	public static final LootItemConditionType HEALTH_BELOW = new LootItemConditionType(HealthBelowCondition.CODEC);
	public static final LootItemConditionType KILLING_BLOW = new LootItemConditionType(KillingBlowCondition.CODEC);

	private ModEnchantments() {
	}
	/** Registers the effect and condition types. */
	public static void register(IEventBus modBus) {
		modBus.addListener((RegisterEvent event) -> {
			event.register(Registries.LOOT_CONDITION_TYPE, Weaponry.id("full_charge"), () -> FULL_CHARGE);
			event.register(Registries.LOOT_CONDITION_TYPE, Weaponry.id("health_below"), () -> HEALTH_BELOW);
			event.register(Registries.LOOT_CONDITION_TYPE, Weaponry.id("killing_blow"), () -> KILLING_BLOW);
			event.register(Registries.ENCHANTMENT_ENTITY_EFFECT_TYPE, Weaponry.id("bleed"), () -> BleedEnchantmentEffect.CODEC);
			event.register(Registries.ENCHANTMENT_ENTITY_EFFECT_TYPE, Weaponry.id("heal"), () -> HealEnchantmentEffect.CODEC);
		});
	}


	/** The level of {@code enchantment} on {@code stack}, on either side; 0 without it. */
	public static int level(ItemStack stack, ResourceKey<Enchantment> enchantment) {
		var enchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
		for (Holder<Enchantment> holder : enchantments.keySet()) {
			if (holder.is(enchantment)) {
				return enchantments.getLevel(holder);
			}
		}
		return 0;
	}

	private static ResourceKey<Enchantment> key(String name) {
		return ResourceKey.create(Registries.ENCHANTMENT, Weaponry.id(name));
	}

	private static TagKey<Item> itemTag(String name) {
		return TagKey.create(Registries.ITEM, Weaponry.id(name));
	}
}
