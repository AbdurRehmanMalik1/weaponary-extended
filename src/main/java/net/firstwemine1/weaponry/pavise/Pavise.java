package net.firstwemine1.weaponry.pavise;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.KitBlockItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * The pavise: a tall wooden shield set down in front of you, cover for archers. Crouch behind it to hide, stand to
 * shoot over. See pixel-art/weaponry/docs/hold-the-line.md §3.
 */
public final class Pavise {
	public static final String ID = "pavise";
	// Made during registration (RegisterEvent): blocks and items can only be created while the registries are open.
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
		modBus.addListener((RegisterEvent event) -> {
			event.register(Registries.BLOCK, helper -> {
				BLOCK = new PaviseBlock(BlockBehaviour.Properties.of()
						.setId(ResourceKey.create(Registries.BLOCK, Weaponry.id(ID)))
						.mapColor(MapColor.WOOD)
						.instrument(NoteBlockInstrument.BASS)
						.strength(1.0f)
						.sound(SoundType.WOOD)
						.noOcclusion()
						.ignitedByLava()
						.pushReaction(PushReaction.DESTROY));
				helper.register(Weaponry.id(ID), BLOCK);
			});
			event.register(Registries.ITEM, helper -> {
				ITEM = new KitBlockItem(BLOCK, new Item.Properties().stacksTo(16)
						.useBlockDescriptionPrefix().setId(ResourceKey.create(Registries.ITEM, Weaponry.id(ID))), ID, DESCRIPTION);
				helper.register(Weaponry.id(ID), ITEM);
			});
		});
	}
}
