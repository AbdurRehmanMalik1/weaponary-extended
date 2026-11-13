package net.firstwemine1.weaponry.test;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;

/** Runs {@link NewMaterialsCheck}: every netherite (and copper, where the game has it) weapon is wired up. */
public class NewMaterialsGameTest implements FabricGameTest {
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyNewMaterialWeapon(GameTestHelper helper) {
		List<String> failures = NewMaterialsCheck.run();
		if (!failures.isEmpty()) {
			throw new GameTestAssertException(failures.size() + " problems in " + NewMaterialsCheck.checked + " weapons: "
					+ String.join("; ", failures));
		}
		Weaponry.LOGGER.info("New materials: {} weapons checked", NewMaterialsCheck.checked);
		helper.succeed();
	}
}
