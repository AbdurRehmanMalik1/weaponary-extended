package net.firstwemine1.weaponry.blowgun;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Client to server: step the held blowgun's loaded dart to the next (+1) or previous (-1) type the player has. */
public final class SelectDartPayload {
	private final int step;

	public SelectDartPayload(int step) {
		this.step = step;
	}

	public int step() {
		return step;
	}

	public static final ResourceLocation ID = Weaponry.id("select_dart");

	public FriendlyByteBuf write() {
		FriendlyByteBuf buf = PacketByteBufs.create();
		buf.writeVarInt(step);
		return buf;
	}

	public static SelectDartPayload read(FriendlyByteBuf buf) {
		return new SelectDartPayload(buf.readVarInt());
	}
}
