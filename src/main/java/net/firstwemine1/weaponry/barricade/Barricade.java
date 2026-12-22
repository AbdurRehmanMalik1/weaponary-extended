package net.firstwemine1.weaponry.barricade;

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
 * The barricade: a folding wooden frame that closes a path three blocks wide. Nothing on foot or mounted gets over
 * it, but arrows fly through. See pixel-art/weaponry/docs/hold-the-line.md §4.
 */
public final class Barricade {
	public static final String ID = "barricade";
	// Made during registration (RegisterEvent): blocks and items can only be created while the registries are open.
	public static BarricadeBlock BLOCK;
	public static KitBlockItem ITEM;
	/** Tooltip lines, each starting with the ability's name. */
	public static final List<String> DESCRIPTION = List.of(
			"Unfold (use on a block): sets up a frame 3 blocks wide across your view. A side without room is left out.",
			"Hold: too high to jump, on foot or mounted. Mobs walk around it. Arrows fly through the gaps.",
			"Fold: break any part to get the whole barricade back.");

	private Barricade() {
	}

	public static void register(IEventBus modBus) {
		modBus.addListener((RegisterEvent event) -> {
			event.register(Registries.BLOCK, helper -> {
				BLOCK = new BarricadeBlock(BlockBehaviour.Properties.of()
						.setId(ResourceKey.create(Registries.BLOCK, Weaponry.id(ID)))
						.mapColor(MapColor.WOOD)
						.instrument(NoteBlockInstrument.BASS)
						.strength(1.0f)
						.sound(SoundType.WOOD)
						.noOcclusion()
						.dynamicShape()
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
		// Mobs treat it like a fence (BarricadeBlock.getBlockPathType).
	}
}
