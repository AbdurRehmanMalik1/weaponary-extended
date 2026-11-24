package net.firstwemine1.weaponry.blowgun;

import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.network.FriendlyByteBuf;

/** Client to server: step the held blowgun's loaded dart to the next (+1) or previous (-1) type the player has. */
public record SelectDartPayload(int step) implements FabricPacket {
	public static final PacketType<SelectDartPayload> TYPE = PacketType.create(Weaponry.id("select_dart"), buf -> new SelectDartPayload(buf.readVarInt()));

	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeVarInt(step);
	}

	@Override
	public PacketType<?> getType() {
		return TYPE;
	}
}
