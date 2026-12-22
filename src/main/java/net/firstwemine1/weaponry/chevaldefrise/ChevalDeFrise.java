package net.firstwemine1.weaponry.chevaldefrise;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.KitBlockItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;

/**
 * The cheval de frise: a log studded with stakes, the block against cavalry. It hurts to touch, mounts can't get
 * over it, and a mount that charges into it is hurt and throws its rider. See
 * pixel-art/weaponry/docs/hold-the-line.md §5.
 */
public final class ChevalDeFrise {
	public static final String ID = "cheval_de_frise";
	// Made during registration (RegisterEvent): blocks and items can only be created while the registries are open.
	public static ChevalDeFriseBlock BLOCK;
	public static KitBlockItem ITEM;
	/** Tooltip lines, each starting with the ability's name. */
	public static final List<String> DESCRIPTION = List.of(
			"Spikes: touching it deals 2 damage every half second. Mobs walk around it.",
			"Horse Breaker: mounts can't jump it, and won't take off near one. A mount that runs into it at speed takes 6 damage and throws its rider, who is stunned.");
	/** "was impaled on a cheval de frise": data/weaponry/damage_type/cheval_de_frise.json. */
	public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Weaponry.id(ID));

	/** How close (blocks, sideways from the mount's hitbox) a cheval de frise stops a mount taking off. */
	public static final double JUMP_REFUSAL_REACH = 2.5;

	private ChevalDeFrise() {
	}

	/** Whether {@code mount} refuses to jump: a cheval de frise near it, from a block below its feet to one above. */
	public static boolean refusesJump(Entity mount) {
		AABB box = mount.getBoundingBox();
		AABB near = new AABB(box.minX, box.minY - 1, box.minZ, box.maxX, box.minY + 1, box.maxZ)
				.inflate(JUMP_REFUSAL_REACH, 0, JUMP_REFUSAL_REACH);
		return BlockPos.betweenClosedStream(near).anyMatch(pos -> mount.level().getBlockState(pos).is(BLOCK));
	}

	public static void register(IEventBus modBus) {
		modBus.addListener((RegisterEvent event) -> {
			event.register(Registries.BLOCK, helper -> {
				BLOCK = new ChevalDeFriseBlock(BlockBehaviour.Properties.of()
						.setId(ResourceKey.create(Registries.BLOCK, Weaponry.id(ID)))
						.mapColor(MapColor.WOOD)
						.instrument(NoteBlockInstrument.BASS)
						.strength(2.0f)
						.sound(SoundType.WOOD)
						.noOcclusion()
						.dynamicShape()
						.ignitedByLava());
				helper.register(Weaponry.id(ID), BLOCK);
			});
			event.register(Registries.ITEM, helper -> {
				ITEM = new KitBlockItem(BLOCK, new Item.Properties().stacksTo(16)
						.useBlockDescriptionPrefix().setId(ResourceKey.create(Registries.ITEM, Weaponry.id(ID))), ID, DESCRIPTION);
				helper.register(Weaponry.id(ID), ITEM);
			});
		});
		// Like caltrops and sweet berry bushes, something that hurts to path around (ChevalDeFriseBlock.getBlockPathType).
	}
}
