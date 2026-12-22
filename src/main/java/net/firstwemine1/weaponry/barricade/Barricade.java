package net.firstwemine1.weaponry.barricade;

import java.util.Arrays;
import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.KitBlockItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraft.item.Item;
import net.minecraft.block.SoundType;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.material.Material;
import net.minecraft.block.material.MaterialColor;

/**
 * The barricade: a folding wooden frame that closes a path three blocks wide. Nothing on foot or mounted gets over
 * it, but arrows fly through. See pixel-art/weaponry/docs/hold-the-line.md §4.
 */
public final class Barricade {
	public static final String ID = "barricade";
	// Made during registration (RegistryEvent.Register): blocks and items can only be created while the registries are open.
	public static BarricadeBlock BLOCK;
	public static KitBlockItem ITEM;
	/** Tooltip lines, each starting with the ability's name. */
	public static final List<String> DESCRIPTION = java.util.Arrays.asList(
			"Unfold (use on a block): sets up a frame 3 blocks wide across your view. A side without room is left out.",
			"Hold: too high to jump, on foot or mounted. Mobs walk around it. Arrows fly through the gaps.",
			"Fold: break any part to get the whole barricade back.");

	private Barricade() {
	}

	public static void register(IEventBus modBus) {
		modBus.addGenericListener(net.minecraft.block.Block.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.block.Block> event) -> {
			BLOCK = new BarricadeBlock(AbstractBlock.Properties.of(Material.WOOD, MaterialColor.WOOD)
					.strength(1.0f)
					.sound(SoundType.WOOD)
					.noOcclusion()
					.dynamicShape());
			event.getRegistry().register(BLOCK.setRegistryName(Weaponry.id(ID)));
		});
		modBus.addGenericListener(net.minecraft.item.Item.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.item.Item> event) -> {
			ITEM = new KitBlockItem(BLOCK, new Item.Properties().tab(net.firstwemine1.weaponry.item.ModItems.TAB).stacksTo(16), ID, DESCRIPTION);
			event.getRegistry().register(ITEM.setRegistryName(Weaponry.id(ID)));
		});
		// Mobs treat it like a fence (BarricadeBlock.getAiPathNodeType).
	}
}
