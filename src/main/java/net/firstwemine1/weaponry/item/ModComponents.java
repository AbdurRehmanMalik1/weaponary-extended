package net.firstwemine1.weaponry.item;

import net.firstwemine1.weaponry.crossbow.Magazine;
import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Item data components the mod adds. */
public final class ModComponents {
	private static final DeferredRegister.DataComponents COMPONENTS =
			DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Weaponry.MOD_ID);

	/** Id of {@link #FLIPPED}. The war pick's item definition switches model on it ({@code has_component}). */
	public static final ResourceLocation FLIPPED_ID = Weaponry.id("flipped");
	/** Present while a war pick is held the other way round, pick first (it mines). */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> FLIPPED = COMPONENTS.registerComponentType(
			FLIPPED_ID.getPath(), builder -> builder
					.persistent(Unit.CODEC)
					.networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

	/** The arrows in a rapid crossbow. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Magazine>> MAGAZINE = COMPONENTS.registerComponentType(
			"magazine", builder -> builder.persistent(Magazine.CODEC).networkSynchronized(Magazine.STREAM_CODEC));

	/**
	 * How far an open parasol is tipped, in degrees up from the forward horizontal (see ParasolPoseData). Set to the
	 * default each time it opens, changed by scrolling, and synced so other players see the tilt.
	 */
	public static final DataComponentType<Integer> PARASOL_TILT = DataComponentType.<Integer>builder()
			.persistent(ExtraCodecs.intRange(0, 180))
			.networkSynchronized(ByteBufCodecs.VAR_INT)
			.build();

	/** Which dart type a blowgun is loaded with (the DartType's ordinal). Set by scrolling while raised, or the key. */
	public static final DataComponentType<Integer> SELECTED_DART = DataComponentType.<Integer>builder()
			.persistent(ExtraCodecs.intRange(0, 63))
			.networkSynchronized(ByteBufCodecs.VAR_INT)
			.build();

	private ModComponents() {
	}

	public static void register(IEventBus modBus) {
		// Plain component types (no registry holder needed), so the shared code reads them like on Fabric.
		COMPONENTS.register("parasol_tilt", () -> PARASOL_TILT);
		COMPONENTS.register("selected_dart", () -> SELECTED_DART);
		COMPONENTS.register(modBus);
	}
}
