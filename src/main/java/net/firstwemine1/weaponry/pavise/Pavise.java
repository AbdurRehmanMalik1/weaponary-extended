package net.firstwemine1.weaponry.pavise;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.KitBlockItem;
import net.minecraftforge.eventbus.api.IEventBus;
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
	// Made during registration (RegistryEvent.Register): blocks and items can only be created while the registries are open.
	public static PaviseBlock BLOCK;
	public static KitBlockItem ITEM;
	/** Tooltip lines, each starting with the ability's name. */
	public static final List<String> DESCRIPTION = List.of(
			"Set Down (use on a block): stands it in front of you, 1.5 blocks tall, facing away from you.",
			"Cover: crouch behind it to hide from shots from the front; stand up to shoot over it.",
			"Wear: it breaks after 24 projectile hits. Broken before that, it drops itself.");

	private Pavise() {
	}

	public static void register(IEventBus modBus) {
		modBus.addGenericListener(net.minecraft.world.level.block.Block.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.world.level.block.Block> event) -> {
			BLOCK = new PaviseBlock(BlockBehaviour.Properties.of(Material.WOOD, MaterialColor.WOOD)
					.strength(1.0f)
					.sound(SoundType.WOOD)
					.noOcclusion());
			event.getRegistry().register(BLOCK.setRegistryName(Weaponry.id(ID)));
		});
		modBus.addGenericListener(net.minecraft.world.item.Item.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.world.item.Item> event) -> {
			ITEM = new KitBlockItem(BLOCK, new Item.Properties().tab(net.firstwemine1.weaponry.item.ModItems.TAB).stacksTo(16), ID, DESCRIPTION);
			event.getRegistry().register(ITEM.setRegistryName(Weaponry.id(ID)));
		});
	}
}
