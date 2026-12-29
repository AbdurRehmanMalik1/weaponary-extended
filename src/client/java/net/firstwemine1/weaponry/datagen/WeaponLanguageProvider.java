package net.firstwemine1.weaponry.datagen;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import net.firstwemine1.weaponry.bow.BowType;
import net.firstwemine1.weaponry.bow.ModBows;
import net.firstwemine1.weaponry.bow.WeaponBowItem;
import net.firstwemine1.weaponry.crossbow.ModCrossbows;
import net.firstwemine1.weaponry.crossbow.RapidCrossbowItem;
import net.firstwemine1.weaponry.crossbow.WeaponCrossbow;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.firstwemine1.weaponry.entity.ModEntities;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.firstwemine1.weaponry.item.WeaponType;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricLanguageProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;

public class WeaponLanguageProvider extends FabricLanguageProvider {
	public WeaponLanguageProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	public void generateTranslations(HolderLookup.Provider registries, TranslationBuilder builder) {
		builder.add(ModItems.CREATIVE_TAB_KEY, "Weaponry");
		ModItems.all().forEach(item -> builder.add(item, item.type().singleVersion()
				? item.type().displayName()
				: item.material().displayName() + " " + item.type().displayName()));
		for (BowType type : BowType.values()) {
			builder.add(ModBows.get(type), type.displayName());
			List<String> lines = type.ability().description();
			for (int i = 0; i < lines.size(); i++) {
				builder.add(WeaponBowItem.tooltipKey(type, i), lines.get(i));
			}
		}
		for (Item item : ModCrossbows.all()) {
			WeaponCrossbow crossbow = (WeaponCrossbow) item;
			builder.add(item, crossbow.displayName());
			List<String> lines = crossbow.description();
			for (int i = 0; i < lines.size(); i++) {
				builder.add(ModCrossbows.tooltipKey(crossbow, i), lines.get(i));
			}
		}
		builder.add(RapidCrossbowItem.ARROWS_TOOLTIP_KEY, "Arrows: %s / %s");
		builder.add(net.firstwemine1.weaponry.parasol.Parasol.ITEM, "Parasol");
		for (int i = 0; i < net.firstwemine1.weaponry.parasol.ParasolItem.DESCRIPTION.size(); i++) {
			builder.add(net.firstwemine1.weaponry.parasol.ParasolItem.tooltipKey(i), net.firstwemine1.weaponry.parasol.ParasolItem.DESCRIPTION.get(i));
		}
		builder.add("subtitles.weaponry.parasol.open", "Parasol opens");
		builder.add("subtitles.weaponry.parasol.rain", "Rain patters on a parasol");
		builder.add(net.firstwemine1.weaponry.caltrops.Caltrops.ITEM, "Caltrops");
		builder.add(net.firstwemine1.weaponry.caltrops.Caltrops.BLOCK, "Caltrops");
		builder.add(net.firstwemine1.weaponry.caltrops.Caltrops.THROWN, "Thrown Caltrops");
		for (int i = 0; i < net.firstwemine1.weaponry.caltrops.CaltropsItem.DESCRIPTION.size(); i++) {
			builder.add(net.firstwemine1.weaponry.caltrops.CaltropsItem.tooltipKey(i), net.firstwemine1.weaponry.caltrops.CaltropsItem.DESCRIPTION.get(i));
		}
		// "message_id" of data/weaponry/damage_type/caltrops.json
		builder.add("death.attack.weaponry.caltrops", "%1$s stepped on caltrops");
		builder.add("death.attack.weaponry.caltrops.player", "%1$s stepped on caltrops while fighting %2$s");
		builder.add(net.firstwemine1.weaponry.blowgun.Blowgun.ITEM, "Blowgun");
		// Hold the Line
		builder.add(net.firstwemine1.weaponry.buckler.Buckler.ITEM, "Buckler");
		for (int i = 0; i < net.firstwemine1.weaponry.buckler.BucklerItem.DESCRIPTION.size(); i++) {
			builder.add(net.firstwemine1.weaponry.buckler.BucklerItem.tooltipKey(i), net.firstwemine1.weaponry.buckler.BucklerItem.DESCRIPTION.get(i));
		}
		builder.add(net.firstwemine1.weaponry.pavise.Pavise.BLOCK, "Pavise");
		builder.add(net.firstwemine1.weaponry.barricade.Barricade.BLOCK, "Barricade");
		builder.add(net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise.BLOCK, "Cheval de Frise");
		for (net.firstwemine1.weaponry.item.KitBlockItem kit : List.of(net.firstwemine1.weaponry.pavise.Pavise.ITEM,
				net.firstwemine1.weaponry.barricade.Barricade.ITEM, net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise.ITEM)) {
			for (int i = 0; i < kit.description().size(); i++) {
				builder.add(kit.tooltipKey(i), kit.description().get(i));
			}
		}
		// "message_id" of data/weaponry/damage_type/cheval_de_frise.json
		builder.add("death.attack.weaponry.cheval_de_frise", "%1$s was impaled on a cheval de frise");
		builder.add("death.attack.weaponry.cheval_de_frise.player", "%1$s was impaled on a cheval de frise while fighting %2$s");
		for (int i = 0; i < net.firstwemine1.weaponry.blowgun.BlowgunItem.DESCRIPTION.size(); i++) {
			builder.add(net.firstwemine1.weaponry.blowgun.BlowgunItem.tooltipKey(i), net.firstwemine1.weaponry.blowgun.BlowgunItem.DESCRIPTION.get(i));
		}
		for (net.firstwemine1.weaponry.blowgun.DartType type : net.firstwemine1.weaponry.blowgun.DartType.values()) {
			builder.add(net.firstwemine1.weaponry.blowgun.Blowgun.dart(type), type.displayName());
			builder.add(net.firstwemine1.weaponry.blowgun.DartItem.tooltipKey(type), "On hit: " + type.effect());
		}
		builder.add(net.firstwemine1.weaponry.blowgun.Blowgun.DART, "Dart");
		builder.add(net.firstwemine1.weaponry.blowgun.BlowgunItem.LOADED_TOOLTIP_KEY, "Loaded: %s");
		builder.add(net.firstwemine1.weaponry.blowgun.BlowgunItem.LOADED_MESSAGE_KEY, "Loaded: %s (%s)");
		builder.add(net.firstwemine1.weaponry.blowgun.BlowgunItem.NO_DARTS_MESSAGE_KEY, "No darts to load");
		builder.add("key.weaponry.next_dart", "Next Blowgun Dart");
		builder.add("key.category.weaponry.weaponry", "Weaponry");
		builder.add("subtitles.weaponry.blowgun.shoot", "Blowgun puffs");
		// The ".desc" lines are what mods that explain enchantments (Enchantment Descriptions) look for.
		builder.add("enchantment.weaponry.serration", "Serration");
		builder.add("enchantment.weaponry.serration.desc", "Full-charge hits have a chance to cause Bleed.");
		builder.add("enchantment.weaponry.venom", "Venom");
		builder.add("enchantment.weaponry.venom.desc", "Full-charge hits have a chance to poison the target.");
		builder.add("enchantment.weaponry.chill", "Chill");
		builder.add("enchantment.weaponry.chill.desc", "Full-charge hits have a chance to slow the target.");
		builder.add("enchantment.weaponry.concussion", "Concussion");
		builder.add("enchantment.weaponry.concussion.desc", "Full-charge hits have a chance to Daze the target.");
		builder.add("enchantment.weaponry.executioner", "Executioner");
		builder.add("enchantment.weaponry.executioner.desc", "Deals more damage to targets below half health.");
		builder.add("enchantment.weaponry.siphon", "Siphon");
		builder.add("enchantment.weaponry.siphon.desc", "Heals you when you kill something with the weapon.");
		builder.add("enchantment.weaponry.rush", "Rush");
		builder.add("enchantment.weaponry.rush.desc", "Makes you faster for a moment when you kill something with the weapon.");
		builder.add("enchantment.weaponry.longline", "Longline");
		builder.add("enchantment.weaponry.longline.desc", "Gives the rope dart a longer rope.");
		builder.add("enchantment.weaponry.quick_reel", "Quick Reel");
		builder.add("enchantment.weaponry.quick_reel.desc", "Drags targets and climbs the rope faster.");
		builder.add(ModEntities.THROWN_WEAPON, "Thrown Weapon");
		builder.add(ModEntities.ROPE_DART, "Rope Dart");

		builder.add(ModEffects.BLEED.value().getDescriptionId(), "Bleed");
		builder.add(ModEffects.STAGGER.value().getDescriptionId(), "Stagger");
		builder.add(ModEffects.STUN.value().getDescriptionId(), "Stun");
		builder.add(ModEffects.DAZE.value().getDescriptionId(), "Daze");
		// "message_id" of data/weaponry/damage_type/bleed.json
		builder.add("death.attack.weaponry.bleed", "%1$s bled out");
		builder.add("death.attack.weaponry.bleed.player", "%1$s bled out while fighting %2$s");

		for (WeaponType type : WeaponType.values()) {
			List<String> lines = type.ability().description();
			for (int i = 0; i < lines.size(); i++) {
				builder.add(WeaponItem.tooltipKey(type, i), lines.get(i));
			}
		}
		builder.add(WeaponItem.TWO_HANDED_TOOLTIP_KEY, "Two-handed: needs both hands");
		builder.add(WeaponItem.TWO_HANDED_MESSAGE_KEY, "%s needs both hands");
		builder.add(WeaponItem.TWO_HANDED_MOVED_KEY, "%s needs both hands: %s moved to your inventory");
		builder.add(WeaponItem.TWO_HANDED_FULL_KEY, "%s needs both hands: no room for %s, off hand blocked");
	}
}
