package net.firstwemine1.weaponry.parasol;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Client to server, when the player scrolls with the parasol open: the tilt they want, in degrees. */
public final class ParasolTiltPayload {
	private final int tilt;

	public ParasolTiltPayload(int tilt) {
		this.tilt = tilt;
	}

	public int tilt() {
		return tilt;
	}

	public static final ResourceLocation ID = Weaponry.id("parasol_tilt");

	public FriendlyByteBuf write() {
		FriendlyByteBuf buf = PacketByteBufs.create();
		buf.writeVarInt(tilt);
		return buf;
	}

	public static ParasolTiltPayload read(FriendlyByteBuf buf) {
		return new ParasolTiltPayload(buf.readVarInt());
	}
}
