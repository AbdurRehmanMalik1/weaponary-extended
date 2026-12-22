package net.firstwemine1.weaponry.barricade;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.KitBlockItem;
import net.fabricmc.fabric.api.registry.LandPathNodeTypesRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathType;

/**
 * The barricade: a folding wooden frame that closes a path three blocks wide. Nothing on foot or mounted gets over
 * it, but arrows fly through. See pixel-art/weaponry/docs/hold-the-line.md §4.
 */
public final class Barricade {
	public static final String ID = "barricade";
	public static final BarricadeBlock BLOCK = new BarricadeBlock(BlockBehaviour.Properties.of()
			.setId(ResourceKey.create(Registries.BLOCK, Weaponry.id(ID)))
			.mapColor(MapColor.WOOD)
			.instrument(NoteBlockInstrument.BASS)
			.strength(1.0f)
			.sound(SoundType.WOOD)
			.noOcclusion()
			.dynamicShape()
			.ignitedByLava()
			.pushReaction(PushReaction.DESTROY));
	public static final KitBlockItem ITEM = new KitBlockItem(BLOCK, new Item.Properties().stacksTo(16)
			.useBlockDescriptionPrefix().setId(ResourceKey.create(Registries.ITEM, Weaponry.id(ID))), ID,
			List.of(
					"Unfold (use on a block): sets up a frame 3 blocks wide across your view. A side without room is left out.",
					"Hold: too high to jump, on foot or mounted. Mobs walk around it. Arrows fly through the gaps.",
					"Fold: break any part to get the whole barricade back."));

	private Barricade() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.BLOCK, Weaponry.id(ID), BLOCK);
		Registry.register(BuiltInRegistries.ITEM, Weaponry.id(ID), ITEM);
		// Like a fence: mobs don't try to jump it.
		LandPathNodeTypesRegistry.register(BLOCK, PathType.FENCE, null);
	}
}
