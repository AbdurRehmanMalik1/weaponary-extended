package net.firstwemine1.weaponry.parasol;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server, when the player scrolls with the parasol open: the tilt they want, in degrees. */
public record ParasolTiltPayload(int tilt) implements CustomPacketPayload {
	public static final Type<ParasolTiltPayload> TYPE = new Type<>(Weaponry.id("parasol_tilt"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ParasolTiltPayload> CODEC =
			ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().map(ParasolTiltPayload::new, ParasolTiltPayload::tilt);

	@Override
	public Type<ParasolTiltPayload> type() {
		return TYPE;
	}
}
