package net.firstwemine1.weaponry.chevaldefrise;

import java.util.Arrays;
import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.KitBlockItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.DamageSource;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.block.SoundType;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.material.Material;
import net.minecraft.block.material.MaterialColor;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * The cheval de frise: a log studded with stakes, the block against cavalry. It hurts to touch, mounts can't get
 * over it, and a mount that charges into it is hurt and throws its rider. See
 * pixel-art/weaponry/docs/hold-the-line.md §5.
 */
public final class ChevalDeFrise {
	public static final String ID = "cheval_de_frise";
	// Made during registration (RegistryEvent.Register): blocks and items can only be created while the registries are open.
	public static ChevalDeFriseBlock BLOCK;
	public static KitBlockItem ITEM;
	/** Tooltip lines, each starting with the ability's name. */
	public static final List<String> DESCRIPTION = java.util.Arrays.asList(
			"Spikes: touching it deals 2 damage every half second. Mobs walk around it.",
			"Horse Breaker: mounts can't jump it, and won't take off near one. A mount that runs into it at speed takes 6 damage and throws its rider, who is stunned.");
	/** "was impaled on a cheval de frise" (death.attack.weaponry.cheval_de_frise). */
	public static final DamageSource DAMAGE = new DamageSource("weaponry." + ID) {
	};

	/** How close (blocks, sideways from the mount's hitbox) a cheval de frise stops a mount taking off. */
	public static final double JUMP_REFUSAL_REACH = 2.5;

	private ChevalDeFrise() {
	}

	/** Whether {@code mount} refuses to jump: a cheval de frise near it, from a block below its feet to one above. */
	public static boolean refusesJump(Entity mount) {
		AxisAlignedBB box = mount.getBoundingBox();
		AxisAlignedBB near = new AxisAlignedBB(box.minX, box.minY - 1, box.minZ, box.maxX, box.minY + 1, box.maxZ)
				.inflate(JUMP_REFUSAL_REACH, 0, JUMP_REFUSAL_REACH);
		return BlockPos.betweenClosedStream(near).anyMatch(pos -> mount.level.getBlockState(pos).is(BLOCK));
	}

	public static void register(IEventBus modBus) {
		modBus.addGenericListener(net.minecraft.block.Block.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.block.Block> event) -> {
			BLOCK = new ChevalDeFriseBlock(AbstractBlock.Properties.of(Material.WOOD, MaterialColor.WOOD)
					.strength(2.0f)
					.sound(SoundType.WOOD)
					.noOcclusion()
					.dynamicShape());
			event.getRegistry().register(BLOCK.setRegistryName(Weaponry.id(ID)));
		});
		modBus.addGenericListener(net.minecraft.item.Item.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.item.Item> event) -> {
			ITEM = new KitBlockItem(BLOCK, new Item.Properties().tab(net.firstwemine1.weaponry.item.ModItems.TAB).stacksTo(16), ID, DESCRIPTION);
			event.getRegistry().register(ITEM.setRegistryName(Weaponry.id(ID)));
		});
		// Like caltrops and sweet berry bushes, something that hurts to path around (ChevalDeFriseBlock.getAiPathNodeType).
	}
}
