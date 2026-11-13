package net.firstwemine1.weaponry.test;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

/** Runs {@link NewMaterialsCheck}: every netherite (and copper, where the game has it) weapon is wired up. */
public class NewMaterialsGameTest {
	@GameTest
	public void everyNewMaterialWeapon(GameTestHelper helper) {
		List<String> failures = NewMaterialsCheck.run();
		if (!failures.isEmpty()) {
			throw new GameTestAssertException(Component.literal(failures.size() + " problems in " + NewMaterialsCheck.checked + " weapons: "
					+ String.join("; ", failures)), 0);
		}
		Weaponry.LOGGER.info("New materials: {} weapons checked", NewMaterialsCheck.checked);
		helper.succeed();
	}
}
