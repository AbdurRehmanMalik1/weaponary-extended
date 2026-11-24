package net.firstwemine1.weaponry.blowgun;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: step the held blowgun's loaded dart to the next (+1) or previous (-1) type the player has. */
public record SelectDartPayload(int step) implements CustomPacketPayload {
	public static final Type<SelectDartPayload> TYPE = new Type<>(Weaponry.id("select_dart"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SelectDartPayload> CODEC =
			ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().map(SelectDartPayload::new, SelectDartPayload::step);

	@Override
	public Type<SelectDartPayload> type() {
		return TYPE;
	}
}
