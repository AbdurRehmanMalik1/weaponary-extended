package net.firstwemine1.weaponry.parasol;

import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.network.FriendlyByteBuf;

/** Client to server, when the player scrolls with the parasol open: the tilt they want, in degrees. */
public record ParasolTiltPayload(int tilt) implements FabricPacket {
	public static final PacketType<ParasolTiltPayload> TYPE = PacketType.create(Weaponry.id("parasol_tilt"), buf -> new ParasolTiltPayload(buf.readVarInt()));

	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeVarInt(tilt);
	}

	@Override
	public PacketType<?> getType() {
		return TYPE;
	}
}
