package net.firstwemine1.weaponry.e2e;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.WorldGenSettings;

/** The calls {@link MeleeClientE2E} makes that differ between Minecraft versions (this is 1.16.5). */
final class Versioned {
	private Versioned() {
	}

	/** Creates and opens a fresh survival world from the title screen. */
	static boolean openWorld(Minecraft client) {
		if (!(client.screen instanceof TitleScreen)) {
			return false;
		}
		GameRules rules = new GameRules();
		rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
		rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
		LevelSettings settings = new LevelSettings("meleeE2E" + System.currentTimeMillis(), GameType.SURVIVAL, false,
				Difficulty.PEACEFUL, true, rules, DataPackConfig.DEFAULT);
		RegistryAccess.RegistryHolder registries = RegistryAccess.builtin();
		client.createLevel(settings.levelName(), settings, registries, WorldGenSettings.makeDefault(
				registries.registryOrThrow(Registry.DIMENSION_TYPE_REGISTRY),
				registries.registryOrThrow(Registry.BIOME_REGISTRY),
				registries.registryOrThrow(Registry.NOISE_GENERATOR_SETTINGS_REGISTRY)));
		return true;
	}

	static ServerLevel level(ServerPlayer player) {
		return player.getLevel();
	}

	static List<Component> tooltip(Minecraft client, ItemStack stack) {
		return stack.getTooltipLines(client.player, TooltipFlag.Default.NORMAL);
	}
}
