package net.firstwemine1.weaponry.e2e;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** The calls {@link MeleeClientE2E} makes that differ between Minecraft versions (this is 1.21.4). */
final class Versioned {
	private Versioned() {
	}

	/** Creates and opens a fresh survival world from the title screen. */
	static boolean openWorld(Minecraft client) {
		if (!(client.screen instanceof TitleScreen)) {
			return false;
		}
		GameRules rules = new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures());
		rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
		rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
		LevelSettings settings = new LevelSettings("meleeE2E" + System.currentTimeMillis(), GameType.SURVIVAL, false,
				Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
		client.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(1, false, false),
				WorldPresets::createNormalWorldDimensions, client.screen);
		return true;
	}

	static boolean noScreen(Minecraft client) {
		return client.screen == null;
	}

	static ServerLevel level(ServerPlayer player) {
		return player.serverLevel();
	}

	static List<Component> tooltip(Minecraft client, ItemStack stack) {
		return stack.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL);
	}

	/** A tame, still horse at the given spot. */
	static Entity spawnHorse(ServerLevel level, double x, double y, double z) {
		Horse horse = EntityType.HORSE.create(level, EntitySpawnReason.COMMAND);
		horse.moveTo(x, y, z, 0, 0);
		horse.setNoAi(true);
		horse.setTamed(true);
		level.addFreshEntity(horse);
		return horse;
	}

	/** A still cow with 100 health at the given spot. */
	static LivingEntity spawnCow(ServerLevel level, double x, double y, double z) {
		Cow cow = EntityType.COW.create(level, EntitySpawnReason.COMMAND);
		cow.moveTo(x, y, z, 0, 0);
		cow.setNoAi(true);
		cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
		cow.setHealth(100);
		level.addFreshEntity(cow);
		return cow;
	}

	static void ride(ServerPlayer player, Entity vehicle) {
		player.startRiding(vehicle, true);
	}

	/** Empties the inventory and puts {@code stack} in the selected first hotbar slot. */
	static void give(ServerPlayer player, ItemStack stack) {
		player.getInventory().clearContent();
		player.getInventory().selected = 0;
		player.getInventory().setItem(0, stack);
		player.inventoryMenu.broadcastChanges();
	}

	static void remove(Entity entity) {
		entity.discard();
	}
}
