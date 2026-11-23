package net.firstwemine1.weaponry.item;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.crossbow.Magazine;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;

/** Item data components the mod adds. */
public final class ModComponents {
	/** Id of {@link #FLIPPED}. The war pick's item definition switches model on it ({@code has_component}). */
	public static final ResourceLocation FLIPPED_ID = Weaponry.id("flipped");
	/** Present while a war pick is held the other way round, pick first (it mines). */
	public static final DataComponentType<Unit> FLIPPED = DataComponentType.<Unit>builder()
			.persistent(Unit.CODEC)
			.networkSynchronized(StreamCodec.unit(Unit.INSTANCE))
			.build();
	/** The arrows loaded in a rapid crossbow. */
	public static final DataComponentType<Magazine> MAGAZINE = DataComponentType.<Magazine>builder()
			.persistent(Magazine.CODEC)
			.networkSynchronized(Magazine.STREAM_CODEC)
			.build();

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

	public static void register() {
		Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, FLIPPED_ID, FLIPPED);
		Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Weaponry.id("magazine"), MAGAZINE);
		Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Weaponry.id("parasol_tilt"), PARASOL_TILT);
		Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Weaponry.id("selected_dart"), SELECTED_DART);
	}
}
