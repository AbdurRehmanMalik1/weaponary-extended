package net.firstwemine1.weaponry.datagen;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import net.firstwemine1.weaponry.bow.ModBows;
import net.firstwemine1.weaponry.crossbow.ModCrossbows;
import net.firstwemine1.weaponry.enchantment.ModEnchantments;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponType;
import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** Vanilla tags that make weapons enchantable and behave like melee weapons (and the hatchet and war pick like mining tools). */
public class WeaponItemTagProvider extends FabricTagProvider.ItemTagProvider {
	public WeaponItemTagProvider(FabricDataOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	protected void addTags(HolderLookup.Provider registries) {
		addAll(ItemTags.SWORD_ENCHANTABLE);
		addAll(ItemTags.SHARP_WEAPON_ENCHANTABLE);
		addAll(ItemTags.WEAPON_ENCHANTABLE);
		addAll(ItemTags.FIRE_ASPECT_ENCHANTABLE);
		addAll(ItemTags.DURABILITY_ENCHANTABLE);
		addAll(ItemTags.BREAKS_DECORATED_POTS);

		// The mod's own enchantments (see ModEnchantments): anything that takes Smite, but the table only offers them on ours.
		getOrCreateTagBuilder(ModEnchantments.MELEE_ENCHANTABLE).forceAddTag(ItemTags.WEAPON_ENCHANTABLE);
		addAll(ModEnchantments.TABLE_ENCHANTABLE);
		var ropeDarts = getOrCreateTagBuilder(ModEnchantments.ROPE_DART_ENCHANTABLE);
		ModItems.variants(WeaponType.ROPE_DART).forEach(ropeDarts::add);

		// The bows take the same enchantments as vanilla's: Power, Punch, Flame, Infinity, Unbreaking, Mending.
		addBows(ItemTags.BOW_ENCHANTABLE);
		addBows(ItemTags.DURABILITY_ENCHANTABLE);
		addBows(ItemTags.VANISHING_ENCHANTABLE);

		// The crossbows take vanilla's crossbow enchantments, except that RapidCrossbowItem refuses Multishot.
		addCrossbows(ItemTags.CROSSBOW_ENCHANTABLE);
		addCrossbows(ItemTags.DURABILITY_ENCHANTABLE);
		addCrossbows(ItemTags.VANISHING_ENCHANTABLE);
		// The parasol takes Unbreaking, Mending and Curse of Vanishing.
		getOrCreateTagBuilder(ItemTags.DURABILITY_ENCHANTABLE).add(net.firstwemine1.weaponry.parasol.Parasol.ITEM);
		getOrCreateTagBuilder(ItemTags.VANISHING_ENCHANTABLE).add(net.firstwemine1.weaponry.parasol.Parasol.ITEM);
		// The blowgun takes Unbreaking, Mending and Curse of Vanishing.
		getOrCreateTagBuilder(ItemTags.DURABILITY_ENCHANTABLE).add(net.firstwemine1.weaponry.blowgun.Blowgun.ITEM);
		getOrCreateTagBuilder(ItemTags.VANISHING_ENCHANTABLE).add(net.firstwemine1.weaponry.blowgun.Blowgun.ITEM);

		// The buckler takes Unbreaking, Mending and Curse of Vanishing.
		getOrCreateTagBuilder(ItemTags.DURABILITY_ENCHANTABLE).add(net.firstwemine1.weaponry.buckler.Buckler.ITEM);
		getOrCreateTagBuilder(ItemTags.VANISHING_ENCHANTABLE).add(net.firstwemine1.weaponry.buckler.Buckler.ITEM);

		// The hatchet chops wood and the flipped war pick mines, so they take Efficiency, Fortune and
		// Silk Touch like an axe or pickaxe.
		for (TagKey<Item> tag : List.of(ItemTags.MINING_ENCHANTABLE, ItemTags.MINING_LOOT_ENCHANTABLE)) {
			var builder = getOrCreateTagBuilder(tag);
			for (WeaponType type : List.of(WeaponType.HATCHET, WeaponType.WAR_PICK)) {
				ModItems.variants(type).forEach(builder::add);
			}
		}
	}

	private void addBows(TagKey<Item> tag) {
		var builder = getOrCreateTagBuilder(tag);
		ModBows.all().forEach(builder::add);
	}

	private void addCrossbows(TagKey<Item> tag) {
		var builder = getOrCreateTagBuilder(tag);
		ModCrossbows.all().forEach(builder::add);
	}

	private void addAll(TagKey<Item> tag) {
		var builder = getOrCreateTagBuilder(tag);
		ModItems.all().forEach(builder::add);
	}
}
