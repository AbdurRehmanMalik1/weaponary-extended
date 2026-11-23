package net.firstwemine1.weaponry.test;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** Crafts a 3x3 grid (row by row, {@code Items.AIR} for empty) the way a crafting table would. */
final class TestCrafting {
	private TestCrafting() {
	}

	/** What the grid crafts, count included, or an empty stack. */
	static ItemStack craft(GameTestHelper helper, Item... grid) {
		ServerLevel level = helper.getLevel();
		List<ItemStack> stacks = new ArrayList<>();
		for (Item item : grid) {
			stacks.add(new ItemStack(item));
		}
		CraftingInput input = CraftingInput.of(3, 3, stacks);
		return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
				.map(recipe -> recipe.value().assemble(input, level.registryAccess()))
				.orElse(ItemStack.EMPTY);
	}
}
