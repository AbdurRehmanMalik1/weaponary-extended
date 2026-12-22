package net.firstwemine1.weaponry.datagen;

import java.util.concurrent.CompletableFuture;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.bow.BowType;
import net.firstwemine1.weaponry.bow.ModBows;
import net.firstwemine1.weaponry.crossbow.ModCrossbows;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.firstwemine1.weaponry.item.WeaponMaterial;
import net.firstwemine1.weaponry.item.WeaponType;
import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.SmithingTransformRecipeBuilder;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Crafting recipes. M = tier material, S = stick, C = chain, X = string, L = leather. Shapes avoid every vanilla tool/weapon pattern
 * and each other (vanilla shaped recipes also match mirrored, which was checked too).
 *
 * <p>Bows follow vanilla's bow layout (the bow on the left, string down the right), from
 * {@code pixel-art/weaponry/docs/bow-stats.md} §6: S = stick, X = string, L = leather, I = iron ingot, G = gold ingot.
 *
 * <p>Crossbows follow vanilla's crossbow layout, from {@code crossbow-stats.md} §6: S = stick, I = iron ingot,
 * X = string, H = tripwire hook, L = lapis lazuli, D = dispenser.
 */
public class WeaponRecipeProvider extends FabricRecipeProvider {
	public WeaponRecipeProvider(FabricDataOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	public void buildRecipes(RecipeOutput output) {
		for (WeaponItem item : ModItems.all()) {
			if (item.material() == WeaponMaterial.NETHERITE) {
				netheriteUpgrade(output, item);
				continue;
			}
			ShapedRecipeBuilder builder = ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, item);
			for (String row : pattern(item)) {
				builder.pattern(row);
			}
			MaterialInput material = materialInput(item);
			builder.define('M', material.ingredient());
			// A key defined but missing from the pattern fails datagen, so only define the ones used.
			String keys = String.join("", pattern(item));
			if (keys.indexOf('S') >= 0) {
				builder.define('S', Items.STICK);
			}
			if (keys.indexOf('C') >= 0) {
				builder.define('C', Items.CHAIN);
			}
			if (keys.indexOf('X') >= 0) {
				builder.define('X', Items.STRING);
			}
			if (keys.indexOf('L') >= 0) {
				builder.define('L', Items.LEATHER);
			}
			builder.unlockedBy(material.criterionName(), material.criterion())
					.save(output);
		}
		bows(output);
		crossbows(output);
	}

	/** Netherite weapons are smithed from the diamond version, like vanilla's netherite tools. */
	private static void netheriteUpgrade(RecipeOutput output, WeaponItem item) {
		WeaponItem diamond = ModItems.get(item.type(), WeaponMaterial.DIAMOND);
		SmithingTransformRecipeBuilder.smithing(Ingredient.of(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), Ingredient.of(diamond),
						Ingredient.of(Items.NETHERITE_INGOT), RecipeCategory.COMBAT, item)
				.unlocks("has_netherite_ingot", has(Items.NETHERITE_INGOT))
				.save(output, Weaponry.id(ModItems.itemId(item.type(), item.material()) + "_smithing"));
	}

	private static void crossbows(RecipeOutput output) {
		// Blowgun: bamboo on the diagonal, string at the mouth end. Bamboo dart: bamboo over string makes 4.
		ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, net.firstwemine1.weaponry.blowgun.Blowgun.ITEM)
				.pattern("  B").pattern(" B ").pattern("X  ")
				.define('B', Items.BAMBOO).define('X', Items.STRING)
				.unlockedBy(getHasName(Items.BAMBOO), has(Items.BAMBOO)).save(output);
		ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, net.firstwemine1.weaponry.blowgun.Blowgun.dart(net.firstwemine1.weaponry.blowgun.DartType.BAMBOO), 4)
				.pattern("B").pattern("X")
				.define('B', Items.BAMBOO).define('X', Items.STRING)
				.unlockedBy(getHasName(Items.BAMBOO), has(Items.BAMBOO)).save(output);
		// The other darts: 4 bamboo darts and their ingredient make 4.
		for (net.firstwemine1.weaponry.blowgun.DartType type : net.firstwemine1.weaponry.blowgun.DartType.values()) {
			if (type.ingredient() == null) {
				continue;
			}
			net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.COMBAT, net.firstwemine1.weaponry.blowgun.Blowgun.dart(type), 4)
					.requires(net.firstwemine1.weaponry.blowgun.Blowgun.dart(net.firstwemine1.weaponry.blowgun.DartType.BAMBOO), 4).requires(type.ingredient())
					.unlockedBy(getHasName(type.ingredient()), has(type.ingredient())).save(output);
		}
		// Caltrops: five iron nuggets in an X make four.
		ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, net.firstwemine1.weaponry.caltrops.Caltrops.ITEM, 4)
				.pattern("N N").pattern(" N ").pattern("N N")
				.define('N', Items.IRON_NUGGET)
				.unlockedBy(getHasName(Items.IRON_NUGGET), has(Items.IRON_NUGGET)).save(output);
		// Buckler: iron ingots around a plank.
		ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, net.firstwemine1.weaponry.buckler.Buckler.ITEM)
				.pattern(" I ").pattern("IPI").pattern(" I ")
				.define('I', Items.IRON_INGOT).define('P', ItemTags.PLANKS)
				.unlockedBy(getHasName(Items.IRON_INGOT), has(Items.IRON_INGOT)).save(output);
		// Pavise: planks, an iron ingot for the boss, a stick for the prop.
		ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, net.firstwemine1.weaponry.pavise.Pavise.ITEM)
				.pattern("PIP").pattern("PPP").pattern(" S ")
				.define('P', ItemTags.PLANKS).define('I', Items.IRON_INGOT).define('S', Items.STICK)
				.unlockedBy(getHasName(Items.IRON_INGOT), has(Items.IRON_INGOT)).save(output);
		// Barricade: a stick frame with planks across.
		ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, net.firstwemine1.weaponry.barricade.Barricade.ITEM)
				.pattern("S S").pattern("PSP").pattern("S S")
				.define('S', Items.STICK).define('P', ItemTags.PLANKS)
				.unlockedBy(getHasName(Items.STICK), has(Items.STICK)).save(output);
		// Cheval de frise: a log with four stakes makes two.
		ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise.ITEM, 2)
				.pattern("S S").pattern(" L ").pattern("S S")
				.define('S', Items.STICK).define('L', ItemTags.LOGS)
				.unlockedBy(getHasName(Items.STICK), has(Items.STICK)).save(output);
		// Parasol: P = paper, X = string, B = bamboo.
		ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, net.firstwemine1.weaponry.parasol.Parasol.ITEM)
				.pattern("PPP").pattern("XBX").pattern(" B ")
				.define('P', Items.PAPER).define('X', Items.STRING).define('B', Items.BAMBOO)
				.unlockedBy(getHasName(Items.BAMBOO), has(Items.BAMBOO)).save(output);
		ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModCrossbows.HEAVY)
				.pattern("SIS").pattern("XHX").pattern("ISI")
				.define('S', Items.STICK).define('I', Items.IRON_INGOT).define('X', Items.STRING).define('H', Items.TRIPWIRE_HOOK)
				.unlockedBy(getHasName(Items.TRIPWIRE_HOOK), has(Items.TRIPWIRE_HOOK)).save(output);
		ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModCrossbows.RAPID)
				.pattern("LIL").pattern("XHX").pattern(" D ")
				.define('L', Items.LAPIS_LAZULI).define('I', Items.IRON_INGOT).define('X', Items.STRING).define('H', Items.TRIPWIRE_HOOK)
				.define('D', Items.DISPENSER)
				.unlockedBy(getHasName(Items.TRIPWIRE_HOOK), has(Items.TRIPWIRE_HOOK)).save(output);
	}

	private static void bows(RecipeOutput output) {
		for (BowType type : BowType.values()) {
			ShapedRecipeBuilder builder = ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModBows.get(type));
			String[] rows = switch (type) {
				case SELFBOW -> new String[] {" SX", "S  ", " SX"};
				case LONGBOW -> new String[] {"SSX", "L X", "SSX"};
				case RECURVE_BOW -> new String[] {" SX", "I X", " SX"};
				case HORSE_BOW -> new String[] {"GSX", "S X", "GSX"};
			};
			for (String row : rows) {
				builder.pattern(row);
			}
			String keys = String.join("", rows);
			builder.define('S', Items.STICK).define('X', Items.STRING);
			if (keys.indexOf('L') >= 0) {
				builder.define('L', Items.LEATHER);
			}
			if (keys.indexOf('I') >= 0) {
				builder.define('I', Items.IRON_INGOT);
			}
			if (keys.indexOf('G') >= 0) {
				builder.define('G', Items.GOLD_INGOT);
			}
			builder.unlockedBy(getHasName(Items.STRING), has(Items.STRING)).save(output);
		}
	}

	private static String[] pattern(WeaponItem item) {
		return switch (item.type()) {
			case DAGGER -> new String[] {"M", "S"};
			case SABRE -> new String[] {"  M", " M ", "S  "};
			case SCIMITAR -> new String[] {" MM", " M ", "S  "};
			case SPEAR -> new String[] {"  M", " S ", "S  "};
			case PIKE -> new String[] {" MM", " SM", "S  "};
			case LANCE -> new String[] {"  M", "MM ", "S  "};
			case HALBERD -> new String[] {"MMM", " S ", "S  "};
			case HATCHET -> new String[] {"MM", "MS"};
			case WAR_HAMMER -> new String[] {"MMM", "MSM", " S "};
			case CLUB -> new String[] {" M", "S "};
			case RAPIER -> new String[] {"  M", " M ", "MS "};
			case STILETTO -> new String[] {" M ", " M ", "MSM"};
			case HOOK_SWORD -> new String[] {"MM", "M ", "S "};
			case GREATSWORD -> new String[] {" M ", "MMM", " S "};
			case BATTLE_AXE -> new String[] {"M M", "MSM", " S "};
			case WAR_PICK -> new String[] {"MMM", "MS ", " S "};
			case GLAIVE -> new String[] {"  M", " SM", "S  "};
			case SCYTHE -> new String[] {"MMM", "M S", "  S"};
			case MACE -> new String[] {" MM", " MM", "S  "};
			case MORNING_STAR -> new String[] {"M M", " M ", "S  "};
			case FLAIL -> new String[] {"  M", " C ", "S  "};
			case GAUNTLETS -> new String[] {"MMM", " L "};
			case ROPE_DART -> new String[] {"  M", " X ", "X  "};
		};
	}

	private record MaterialInput(Ingredient ingredient, String criterionName, Criterion<InventoryChangeTrigger.TriggerInstance> criterion) {
		static MaterialInput of(TagKey<Item> tag, String name) {
			return new MaterialInput(Ingredient.of(tag), "has_" + name, has(tag));
		}

		static MaterialInput of(Item item) {
			return new MaterialInput(Ingredient.of(item), getHasName(item), has(item));
		}
	}

	private static MaterialInput materialInput(WeaponItem item) {
		return switch (item.material()) {
			// The club is the cheap weapon: a wooden one is carved from a whole log.
			case WOODEN -> item.type() == WeaponType.CLUB
					? MaterialInput.of(ItemTags.LOGS, "logs")
					: MaterialInput.of(ItemTags.PLANKS, "planks");
			case STONE -> MaterialInput.of(ItemTags.STONE_TOOL_MATERIALS, "stone_tool_materials");
			case IRON -> MaterialInput.of(Items.IRON_INGOT);
			case GOLDEN -> MaterialInput.of(Items.GOLD_INGOT);
			case DIAMOND -> MaterialInput.of(Items.DIAMOND);
			case NETHERITE -> throw new IllegalStateException("netherite weapons are smithed, not crafted");
		};
	}
}
