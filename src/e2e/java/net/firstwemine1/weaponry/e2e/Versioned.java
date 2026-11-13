package net.firstwemine1.weaponry.e2e;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.entity.passive.horse.HorseEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.datafix.codec.DatapackCodec;
import net.minecraft.util.registry.DynamicRegistries;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.gen.settings.DimensionGeneratorSettings;
import net.minecraft.world.server.ServerWorld;

/** The calls {@link MeleeClientE2E} makes that differ between Minecraft versions (this is Forge 1.16.5). */
final class Versioned {
	private Versioned() {
	}

	/** Creates and opens a fresh survival world from the title screen. */
	static boolean openWorld(Minecraft client) {
		if (!(client.screen instanceof MainMenuScreen)) {
			return false;
		}
		GameRules rules = new GameRules();
		rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
		rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
		WorldSettings settings = new WorldSettings("meleeE2E" + System.currentTimeMillis(), GameType.SURVIVAL, false,
				Difficulty.PEACEFUL, true, rules, DatapackCodec.DEFAULT);
		DynamicRegistries.Impl registries = DynamicRegistries.builtin();
		client.createLevel(settings.levelName(), settings, registries, DimensionGeneratorSettings.makeDefault(
				registries.registryOrThrow(Registry.DIMENSION_TYPE_REGISTRY),
				registries.registryOrThrow(Registry.BIOME_REGISTRY),
				registries.registryOrThrow(Registry.NOISE_GENERATOR_SETTINGS_REGISTRY)));
		return true;
	}

	static boolean noScreen(Minecraft client) {
		return client.screen == null;
	}

	static ServerWorld level(ServerPlayerEntity player) {
		return player.getLevel();
	}

	static List<ITextComponent> tooltip(Minecraft client, ItemStack stack) {
		return stack.getTooltipLines(client.player, ITooltipFlag.TooltipFlags.NORMAL);
	}

	/** A tame, still horse at the given spot. */
	static Entity spawnHorse(ServerWorld level, double x, double y, double z) {
		HorseEntity horse = EntityType.HORSE.create(level);
		horse.moveTo(x, y, z, 0, 0);
		horse.setNoAi(true);
		horse.setTamed(true);
		level.addFreshEntity(horse);
		return horse;
	}

	/** A still cow with 100 health at the given spot. */
	static LivingEntity spawnCow(ServerWorld level, double x, double y, double z) {
		CowEntity cow = EntityType.COW.create(level);
		cow.moveTo(x, y, z, 0, 0);
		cow.setNoAi(true);
		cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
		cow.setHealth(100);
		level.addFreshEntity(cow);
		return cow;
	}

	static void ride(ServerPlayerEntity player, Entity vehicle) {
		player.startRiding(vehicle, true);
	}

	/** Empties the inventory and puts {@code stack} in the selected first hotbar slot. */
	static void give(ServerPlayerEntity player, ItemStack stack) {
		player.inventory.clearContent();
		player.inventory.selected = 0;
		player.inventory.setItem(0, stack);
		player.inventoryMenu.broadcastChanges();
	}

	static void remove(Entity entity) {
		entity.remove();
	}
}
