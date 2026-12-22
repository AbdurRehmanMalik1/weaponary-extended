package net.firstwemine1.weaponry.datagen;

import net.firstwemine1.weaponry.crossbow.ModCrossbows;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.ability.FlailAbility;
import net.firstwemine1.weaponry.ability.WarPickAbility;
import net.firstwemine1.weaponry.bow.ModBows;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponType;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricModelProvider;
import net.minecraft.data.models.BlockModelGenerators;
import net.minecraft.data.models.ItemModelGenerators;
import net.minecraft.data.models.model.ModelLocationUtils;
import net.minecraft.data.models.model.ModelTemplate;
import net.minecraft.data.models.model.ModelTemplates;
import net.minecraft.data.models.model.TextureMapping;
import net.minecraft.data.models.model.TextureSlot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

public class WeaponModelProvider extends FabricModelProvider {
	/**
	 * For textures drawn mirrored (head top-left, handle bottom-right): handheld, turned a quarter turn
	 * so the grip still sits in the hand. Parent lives in assets/weaponry/models/item/handheld_mirrored.json.
	 */
	private static final ModelTemplate HANDHELD_MIRRORED = new ModelTemplate(
			Optional.of(Weaponry.id("item/handheld_mirrored")), Optional.empty(), TextureSlot.LAYER0);
	/** Bows: vanilla's bow model (its in-hand pose) with our texture. */
	private static final ResourceLocation BOW_PARENT = new ResourceLocation("item/bow");
	/** Crossbows: vanilla's crossbow model (its in-hand pose) with our texture. */
	private static final ResourceLocation CROSSBOW_PARENT = new ResourceLocation("item/crossbow");
	private static final ModelTemplate CROSSBOW = new ModelTemplate(Optional.of(CROSSBOW_PARENT), Optional.empty(), TextureSlot.LAYER0);
	/** Vanilla's load frames: shown while loading, from 0.58 of a full load, and when it's done. */
	private static final float[] CROSSBOW_PULL = {0, 0.58f, 1.0f};

	private static final ModelTemplate BOW = new ModelTemplate(Optional.of(BOW_PARENT), Optional.empty(), TextureSlot.LAYER0);
	/** Vanilla's draw frames: shown while drawing, from 0.65 of a full draw, and from 0.9. */
	private static final float[] PULL = {0, 0.65f, 0.9f};
	/** The flail's wind-up frames: {@code weaponry:spin} is 1/3, 2/3 or 1 while spinning, 0 otherwise. */
	private static final float[] SPIN = {0.33f, 0.66f, 1};

	public WeaponModelProvider(FabricDataGenerator generator) {
		super(generator);
	}

	@Override
	public void generateBlockStateModels(BlockModelGenerators generator) {
	}

	@Override
	public void generateItemModels(ItemModelGenerators generator) {
		// Held like a sword; texture is textures/item/<material>_<weapon>.png
		ModItems.all().forEach(item -> {
			if (item.type() == WeaponType.WAR_PICK) {
				generator.generateFlatItem(item, flippable(item));
			} else if (item.type() == WeaponType.FLAIL) {
				generator.generateFlatItem(item, spinning(item));
			} else {
				generator.generateFlatItem(item, mirrored(item.type()) ? HANDHELD_MIRRORED : ModelTemplates.FLAT_HANDHELD_ITEM);
			}
		});
		ModBows.all().forEach(bow -> generator.generateFlatItem(bow, bow(bow)));
		generator.generateFlatItem(ModCrossbows.HEAVY, crossbow(ModCrossbows.HEAVY, true));
		// The rapid crossbow doesn't take rockets, so it has no firework frame.
		generator.generateFlatItem(ModCrossbows.RAPID, crossbow(ModCrossbows.RAPID, false));
		generator.generateFlatItem(net.firstwemine1.weaponry.parasol.Parasol.ITEM, parasol(net.firstwemine1.weaponry.parasol.Parasol.ITEM));
		// Caltrops: a flat item. The placed patch has its own hand-made block model (assets/.../block/caltrops.json).
		generator.generateFlatItem(net.firstwemine1.weaponry.caltrops.Caltrops.ITEM, ModelTemplates.FLAT_ITEM);
		// Hold the Line: flat items. The placed blocks have hand-made block models (assets/.../block/).
		generator.generateFlatItem(net.firstwemine1.weaponry.buckler.Buckler.ITEM, ModelTemplates.FLAT_ITEM);
		generator.generateFlatItem(net.firstwemine1.weaponry.pavise.Pavise.ITEM, ModelTemplates.FLAT_ITEM);
		generator.generateFlatItem(net.firstwemine1.weaponry.barricade.Barricade.ITEM, ModelTemplates.FLAT_ITEM);
		generator.generateFlatItem(net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise.ITEM, ModelTemplates.FLAT_ITEM);
		// Blowgun held like a tool; the darts are flat items (also drawn in flight by DartRenderer).
		generator.generateFlatItem(net.firstwemine1.weaponry.blowgun.Blowgun.ITEM, ModelTemplates.FLAT_HANDHELD_ITEM);
		for (net.firstwemine1.weaponry.blowgun.DartType type : net.firstwemine1.weaponry.blowgun.DartType.values()) {
			generator.generateFlatItem(net.firstwemine1.weaponry.blowgun.Blowgun.dart(type), ModelTemplates.FLAT_ITEM);
		}
	}

	/** A crossbow, its three load frames and its loaded frames, switched like vanilla's crossbow model. */
	private static ModelTemplate crossbow(Item item, boolean firework) {
		return new OverridingTemplate(CROSSBOW_PARENT) {
			@Override
			JsonArray overrides(BiConsumer<ResourceLocation, Supplier<JsonElement>> output) {
				JsonArray overrides = new JsonArray();
				for (int frame = 0; frame < CROSSBOW_PULL.length; frame++) {
					JsonObject predicate = new JsonObject();
					predicate.addProperty("pulling", 1);
					if (CROSSBOW_PULL[frame] > 0) {
						predicate.addProperty("pull", CROSSBOW_PULL[frame]);
					}
					overrides.add(override(predicate, crossbowFrame(item, "_pulling_" + frame, output)));
				}
				JsonObject charged = new JsonObject();
				charged.addProperty("charged", 1);
				overrides.add(override(charged, crossbowFrame(item, "_arrow", output)));
				if (firework) {
					JsonObject rocket = new JsonObject();
					rocket.addProperty("charged", 1);
					rocket.addProperty("firework", 1);
					overrides.add(override(rocket, crossbowFrame(item, "_firework", output)));
				}
				return overrides;
			}
		};
	}

	private static ResourceLocation crossbowFrame(Item item, String suffix, BiConsumer<ResourceLocation, Supplier<JsonElement>> output) {
		return CROSSBOW.create(ModelLocationUtils.getModelLocation(item, suffix),
				TextureMapping.layer0(TextureMapping.getItemTexture(item, suffix)), output);
	}

	/**
	 * A handheld model that switches to {@code <item>_flipped} (texture of the same name) while the
	 * {@code weaponry:flipped} item property is 1. The client registers that property.
	 */
	private static ModelTemplate flippable(Item item) {
		return new OverridingTemplate(new ResourceLocation("item/handheld")) {
			@Override
			JsonArray overrides(BiConsumer<ResourceLocation, Supplier<JsonElement>> output) {
				ResourceLocation flipped = ModelTemplates.FLAT_HANDHELD_ITEM.create(ModelLocationUtils.getModelLocation(item, "_flipped"),
						TextureMapping.layer0(TextureMapping.getItemTexture(item, "_flipped")), output);
				JsonObject predicate = new JsonObject();
				predicate.addProperty(WarPickAbility.FLIPPED_ID.toString(), 1);
				JsonArray overrides = new JsonArray();
				overrides.add(override(predicate, flipped));
				return overrides;
			}
		};

	}

	/**
	 * The parasol, held like a tool, and its open sprite ({@code parasol_open}), switched by the {@code weaponry:open}
	 * item property while it's open. The client registers that property.
	 */
	private static ModelTemplate parasol(Item item) {
		return new OverridingTemplate(new ResourceLocation("item/handheld")) {
			@Override
			JsonArray overrides(BiConsumer<ResourceLocation, Supplier<JsonElement>> output) {
				ResourceLocation open = ModelTemplates.FLAT_HANDHELD_ITEM.create(ModelLocationUtils.getModelLocation(item, "_open"),
						TextureMapping.layer0(TextureMapping.getItemTexture(item, "_open")), output);
				JsonObject predicate = new JsonObject();
				predicate.addProperty(net.firstwemine1.weaponry.parasol.ParasolItem.OPEN_ID.toString(), 1);
				JsonArray overrides = new JsonArray();
				overrides.add(override(predicate, open));
				return overrides;
			}
		};
	}

	/**
	 * A handheld flail and its three wind-up frames ({@code <flail>_spin_0..2}), switched by the
	 * {@code weaponry:spin} item property. The client registers that property.
	 */
	private static ModelTemplate spinning(Item item) {
		return new OverridingTemplate(new ResourceLocation("item/handheld")) {
			@Override
			JsonArray overrides(BiConsumer<ResourceLocation, Supplier<JsonElement>> output) {
				JsonArray overrides = new JsonArray();
				for (int frame = 0; frame < SPIN.length; frame++) {
					ResourceLocation model = ModelTemplates.FLAT_HANDHELD_ITEM.create(ModelLocationUtils.getModelLocation(item, "_spin_" + frame),
							TextureMapping.layer0(TextureMapping.getItemTexture(item, "_spin_" + frame)), output);
					JsonObject predicate = new JsonObject();
					predicate.addProperty(FlailAbility.SPIN_ID.toString(), SPIN[frame]);
					overrides.add(override(predicate, model));
				}
				return overrides;
			}
		};
	}

	/** A bow and its three draw frames ({@code <bow>_pulling_0..2}), switched like vanilla's bow model. */
	private static ModelTemplate bow(Item item) {
		return new OverridingTemplate(BOW_PARENT) {
			@Override
			JsonArray overrides(BiConsumer<ResourceLocation, Supplier<JsonElement>> output) {
				JsonArray overrides = new JsonArray();
				for (int frame = 0; frame < PULL.length; frame++) {
					ResourceLocation model = BOW.create(ModelLocationUtils.getModelLocation(item, "_pulling_" + frame),
							TextureMapping.layer0(TextureMapping.getItemTexture(item, "_pulling_" + frame)), output);
					JsonObject predicate = new JsonObject();
					predicate.addProperty("pulling", 1);
					if (PULL[frame] > 0) {
						predicate.addProperty("pull", PULL[frame]);
					}
					overrides.add(override(predicate, model));
				}
				return overrides;
			}
		};
	}

	private static JsonObject override(JsonObject predicate, ResourceLocation model) {
		JsonObject override = new JsonObject();
		override.add("predicate", predicate);
		override.addProperty("model", model.toString());
		return override;
	}

	/**
	 * A one-layer item model that also gets {@code overrides}. This version's {@code ModelTemplate} takes no
	 * custom JSON and the generators' output is private, but {@code generateFlatItem} hands its output to the
	 * template, so the template writes the models the overrides point to and adds the overrides itself.
	 */
	private abstract static class OverridingTemplate extends ModelTemplate {
		OverridingTemplate(ResourceLocation parent) {
			super(Optional.of(parent), Optional.empty(), TextureSlot.LAYER0);
		}

		/** Writes the models the overrides point to, and returns the overrides. */
		abstract JsonArray overrides(BiConsumer<ResourceLocation, Supplier<JsonElement>> output);

		@Override
		public ResourceLocation create(ResourceLocation id, TextureMapping textures,
				BiConsumer<ResourceLocation, Supplier<JsonElement>> output) {
			JsonArray overrides = overrides(output);
			return super.create(id, textures, (modelId, json) -> output.accept(modelId, () -> {
				JsonObject model = json.get().getAsJsonObject();
				model.add("overrides", overrides);
				return model;
			}));
		}
	}

	/** Weapons whose texture is mirrored left-right (pixel-art/weaponry/docs/rule.md, Rule 2 exceptions). */
	private static boolean mirrored(WeaponType type) {
		return type == WeaponType.SCYTHE || type == WeaponType.GAUNTLETS;
	}
}
