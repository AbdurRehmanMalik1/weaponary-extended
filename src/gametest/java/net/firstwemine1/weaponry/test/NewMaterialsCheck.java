package net.firstwemine1.weaponry.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.firstwemine1.weaponry.item.WeaponMaterial;
import net.firstwemine1.weaponry.item.WeaponType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Cycles through every weapon in the new materials (netherite, and copper where the game has copper tools)
 * and checks each one exists and is wired up: id, name, durability, damage, fire resistance, recipe,
 * texture and model. Abilities come from the weapon type, so they aren't retested here. (Minecraft 1.21.11.)
 */
public final class NewMaterialsCheck {
	/** How many weapons the last {@link #run()} checked. */
	public static int checked;

	private NewMaterialsCheck() {
	}

	/** Every problem found; empty if all new-material weapons are fine. */
	public static List<String> run() {
		List<String> failures = new ArrayList<>();
		JsonObject lang = json("assets/weaponry/lang/en_us.json");
		checked = 0;
		for (WeaponMaterial material : WeaponMaterial.values()) {
			int baseUses;
			int damageBonus;
			if (material.id().equals("netherite")) {
				baseUses = 2031;
				damageBonus = 4;
			} else if (material.id().equals("copper")) {
				baseUses = 190;
				damageBonus = 1;
			} else {
				continue;
			}
			for (WeaponType type : WeaponType.values()) {
				if (!type.materials().contains(material)) {
					continue;
				}
				checked++;
				String id = material.id() + "_" + type.id();
				String where = id + ": ";
				WeaponItem item = ModItems.get(type, material);
				if (item == null) {
					failures.add(where + "not registered");
					continue;
				}
				ItemStack stack = new ItemStack(item);
				expect(failures, where + "registry id", Weaponry.id(id).toString(), BuiltInRegistries.ITEM.getKey(item).toString());
				String name = lang.has("item.weaponry." + id) ? lang.get("item.weaponry." + id).getAsString() : null;
				expect(failures, where + "name", material.displayName() + " " + type.displayName(), name);
				expect(failures, where + "durability", (int) (baseUses * type.durabilityMultiplier()), stack.getMaxDamage());
				expect(failures, where + "damage", 1.0 + Math.max(0, 3 + damageBonus + type.damageOffset()), attackDamage(stack));
				expect(failures, where + "fire resistant", material.id().equals("netherite"), stack.has(DataComponents.DAMAGE_RESISTANT));
				String recipe = material.id().equals("netherite") ? id + "_smithing" : id;
				String recipeText = text("data/weaponry/recipe/" + recipe + ".json");
				expect(failures, where + "recipe " + recipe + " makes it", true, recipeText != null && recipeText.contains("\"weaponry:" + id + "\""));
				if (material.id().equals("netherite")) {
					expect(failures, where + "smithed from the diamond one", true, recipeText != null && recipeText.contains("\"weaponry:diamond_" + type.id() + "\""));
				}
				expect(failures, where + "texture", true, exists("assets/weaponry/textures/item/" + id + ".png"));
				expect(failures, where + "model", true, exists("assets/weaponry/models/item/" + id + ".json"));
				expect(failures, where + "item definition", true, exists("assets/weaponry/items/" + id + ".json"));
			}
		}
		if (checked == 0) {
			failures.add("no new-material weapons found");
		}
		return failures;
	}

	/** Full-charge melee damage the item gives a player: the player's base 1 plus its attack damage modifiers. */
	private static double attackDamage(ItemStack stack) {
		double damage = 1.0;
		for (ItemAttributeModifiers.Entry entry : stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()) {
			if (entry.attribute().equals(Attributes.ATTACK_DAMAGE)) {
				damage += entry.modifier().amount();
			}
		}
		return damage;
	}

	private static void expect(List<String> failures, String what, Object expected, Object actual) {
		boolean same = expected instanceof Double && actual instanceof Double
				? Math.abs((Double) expected - (Double) actual) < 1.0e-4
				: expected.equals(actual);
		if (!same) {
			failures.add(what + " expected " + expected + ", was " + actual);
		}
	}

	private static boolean exists(String path) {
		return NewMaterialsCheck.class.getClassLoader().getResource(path) != null;
	}

	private static String text(String path) {
		try (InputStream in = NewMaterialsCheck.class.getClassLoader().getResourceAsStream(path)) {
			if (in == null) {
				return null;
			}
			StringBuilder text = new StringBuilder();
			InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8);
			char[] buffer = new char[4096];
			for (int n; (n = reader.read(buffer)) > 0;) {
				text.append(buffer, 0, n);
			}
			return text.toString();
		} catch (Exception e) {
			return null;
		}
	}

	@SuppressWarnings("deprecation")
	private static JsonObject json(String path) {
		String text = text(path);
		if (text == null) {
			throw new IllegalStateException("can't read " + path);
		}
		return new JsonParser().parse(text).getAsJsonObject();
	}
}
