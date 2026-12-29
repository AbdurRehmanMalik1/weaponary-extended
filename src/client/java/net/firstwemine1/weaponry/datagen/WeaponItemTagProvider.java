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
		// The old enchantable/sword tag is split; melee_weapon is its non-sweep half (knockback, looting, ...).
		addAll(ItemTags.MELEE_WEAPON_ENCHANTABLE);
		// Sweeping Edge has a tag of its own: only for the weapons that sweep.
		var sweeping = valueLookupBuilder(ItemTags.SWEEPING_ENCHANTABLE);
		ModItems.all().stream().filter(item -> item.type().sweeps()).forEach(sweeping::add);
		addAll(ItemTags.SHARP_WEAPON_ENCHANTABLE);
		addAll(ItemTags.WEAPON_ENCHANTABLE);
		addAll(ItemTags.FIRE_ASPECT_ENCHANTABLE);
		addAll(ItemTags.DURABILITY_ENCHANTABLE);
		addAll(ItemTags.BREAKS_DECORATED_POTS);

		// The mod's own enchantments (see ModEnchantments): anything that takes Smite, but the table only offers them on ours.
		valueLookupBuilder(ModEnchantments.MELEE_ENCHANTABLE).forceAddTag(ItemTags.WEAPON_ENCHANTABLE);
		addAll(ModEnchantments.TABLE_ENCHANTABLE);
		var ropeDarts = valueLookupBuilder(ModEnchantments.ROPE_DART_ENCHANTABLE);
		ModItems.variants(WeaponType.ROPE_DART).forEach(ropeDarts::add);

		// The bows take the same enchantments as vanilla's: Power, Punch, Flame, Infinity, Unbreaking, Mending.
		addBows(ItemTags.BOW_ENCHANTABLE);
		addBows(ItemTags.DURABILITY_ENCHANTABLE);
		addBows(ItemTags.VANISHING_ENCHANTABLE);

		// The crossbows take vanilla's crossbow enchantments, except that RapidCrossbowItem refuses Multishot.
		addCrossbows(ItemTags.CROSSBOW_ENCHANTABLE);
		addCrossbows(ItemTags.DURABILITY_ENCHANTABLE);
		addCrossbows(ItemTags.VANISHING_ENCHANTABLE);
		// The parasol and blowgun take Unbreaking, Mending and Curse of Vanishing.
		valueLookupBuilder(ItemTags.DURABILITY_ENCHANTABLE).add(net.firstwemine1.weaponry.parasol.Parasol.ITEM).add(net.firstwemine1.weaponry.blowgun.Blowgun.ITEM);
		valueLookupBuilder(ItemTags.VANISHING_ENCHANTABLE).add(net.firstwemine1.weaponry.parasol.Parasol.ITEM).add(net.firstwemine1.weaponry.blowgun.Blowgun.ITEM);

		// The buckler takes Unbreaking, Mending and Curse of Vanishing.
		valueLookupBuilder(ItemTags.DURABILITY_ENCHANTABLE).add(net.firstwemine1.weaponry.buckler.Buckler.ITEM);
		valueLookupBuilder(ItemTags.VANISHING_ENCHANTABLE).add(net.firstwemine1.weaponry.buckler.Buckler.ITEM);

		// The hatchet chops wood and the flipped war pick mines, so they take Efficiency, Fortune and
		// Silk Touch like an axe or pickaxe.
		for (TagKey<Item> tag : List.of(ItemTags.MINING_ENCHANTABLE, ItemTags.MINING_LOOT_ENCHANTABLE)) {
			var builder = valueLookupBuilder(tag);
			for (WeaponType type : List.of(WeaponType.HATCHET, WeaponType.WAR_PICK)) {
				ModItems.variants(type).forEach(builder::add);
			}
		}
	}

	private void addBows(TagKey<Item> tag) {
		var builder = valueLookupBuilder(tag);
		ModBows.all().forEach(builder::add);
	}

	private void addCrossbows(TagKey<Item> tag) {
		var builder = valueLookupBuilder(tag);
		ModCrossbows.all().forEach(builder::add);
	}

	private void addAll(TagKey<Item> tag) {
		var builder = valueLookupBuilder(tag);
		ModItems.all().forEach(builder::add);
	}
}
