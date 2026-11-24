package net.firstwemine1.weaponry.caltrops;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Caltrops: an item you throw (or drop at your feet with sneak + use) that lands as a flat patch of spikes, the
 * {@link CaltropsBlock}. Anything walking through is hurt and slowed, a sneaking player crosses safely, and mobs
 * treat the patch as a hazard and walk around it. See pixel-art/weaponry/docs/utility-weapons.md §3.
 */
public final class Caltrops {
	public static final String ID = "caltrops";
	// Made during registration (RegisterEvent): blocks, items and entity types can only be created while the registries are open.
	public static CaltropsBlock BLOCK;
	public static CaltropsItem ITEM;
	public static EntityType<ThrownCaltrops> THROWN;
	private static final java.util.function.Supplier<CaltropsBlock> NEW_BLOCK = () -> new CaltropsBlock(BlockBehaviour.Properties.of(net.minecraft.world.level.material.Material.DECORATION, net.minecraft.world.level.material.MaterialColor.METAL)
			.noCollission()
			.instabreak()
			.noOcclusion()
			.sound(SoundType.CHAIN));
	private static final java.util.function.Supplier<EntityType<ThrownCaltrops>> NEW_THROWN = () -> EntityType.Builder.<ThrownCaltrops>of(ThrownCaltrops::new, MobCategory.MISC)
			.sized(0.25f, 0.25f)
			.clientTrackingRange(4)
			.updateInterval(10)
			.build("thrown_caltrops");
	/** "stepped on caltrops": data/weaponry/damage_type/caltrops.json. */
	public static final net.minecraft.world.damagesource.DamageSource DAMAGE = new net.minecraft.world.damagesource.DamageSource("weaponry.caltrops") {
		// An anonymous subclass: the constructor is protected on 1.18.2.
	};

	private Caltrops() {
	}

	public static void register(IEventBus modBus) {
		modBus.addGenericListener(net.minecraft.world.level.block.Block.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.world.level.block.Block> event) -> {
			BLOCK = NEW_BLOCK.get();
			event.getRegistry().register(BLOCK.setRegistryName(Weaponry.id(ID)));
		});
		modBus.addGenericListener((Class<net.minecraft.world.entity.EntityType<?>>) (Class<?>) net.minecraft.world.entity.EntityType.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.world.entity.EntityType<?>> event) -> {
			THROWN = NEW_THROWN.get();
			event.getRegistry().register(THROWN.setRegistryName(Weaponry.id("thrown_caltrops")));
		});
		modBus.addGenericListener(net.minecraft.world.item.Item.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.world.item.Item> event) -> {
			ITEM = new CaltropsItem(new Item.Properties().tab(net.firstwemine1.weaponry.item.ModItems.TAB).stacksTo(16));
			event.getRegistry().register(ITEM.setRegistryName(Weaponry.id(ID)));
		});
		// Mobs see the patch like a sweet berry bush (CaltropsBlock.getBlockPathType): something that hurts, to path around.
	}

	/** Whether a caltrops patch can go at {@code pos}: free (air, grass...), no water, solid ground under it. */
	public static boolean canPlace(Level level, BlockPos pos) {
		BlockState here = level.getBlockState(pos);
		return here.getMaterial().isReplaceable() && level.getFluidState(pos).isEmpty() && !here.is(BLOCK)
				&& BLOCK.defaultBlockState().canSurvive(level, pos);
	}

	/** Puts a patch down at {@code pos}, with the landing sound. */
	public static void place(Level level, BlockPos pos) {
		level.setBlockAndUpdate(pos, BLOCK.defaultBlockState());
		level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0f, 1.3f);
	}
}
