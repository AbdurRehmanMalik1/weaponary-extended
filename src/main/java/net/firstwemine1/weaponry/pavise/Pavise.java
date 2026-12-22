package net.firstwemine1.weaponry.pavise;

import java.util.Arrays;
import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.KitBlockItem;
import net.minecraft.core.Registry;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.level.material.MaterialColor;

/**
 * The pavise: a tall wooden shield set down in front of you, cover for archers. Crouch behind it to hide, stand to
 * shoot over. See pixel-art/weaponry/docs/hold-the-line.md §3.
 */
public final class Pavise {
	public static final String ID = "pavise";
	public static final PaviseBlock BLOCK = new PaviseBlock(BlockBehaviour.Properties.of(Material.WOOD, MaterialColor.WOOD)
			.strength(1.0f)
			.sound(SoundType.WOOD)
			.noOcclusion());
	public static final KitBlockItem ITEM = new KitBlockItem(BLOCK, new Item.Properties().tab(net.firstwemine1.weaponry.item.ModItems.tab()).stacksTo(16), ID,
			Arrays.asList(
					"Set Down (use on a block): stands it in front of you, 1.5 blocks tall, facing away from you.",
					"Cover: crouch behind it to hide from shots from the front; stand up to shoot over it.",
					"Wear: it breaks after 24 projectile hits. Broken before that, it drops itself."));

	private Pavise() {
	}

	public static void register() {
		Registry.register(Registry.BLOCK, Weaponry.id(ID), BLOCK);
		Registry.register(Registry.ITEM, Weaponry.id(ID), ITEM);
	}
}
