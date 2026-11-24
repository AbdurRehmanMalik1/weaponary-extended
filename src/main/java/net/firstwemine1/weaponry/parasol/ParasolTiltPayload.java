package net.firstwemine1.weaponry.parasol;

import java.util.function.BiConsumer;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.simple.SimpleChannel;

/** Client to server, when the player scrolls with the parasol open: the tilt they want, in degrees. */
public final class ParasolTiltPayload {
	private static final String PROTOCOL = "1";
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Weaponry.id("parasol_tilt"), () -> PROTOCOL,
			NetworkRegistry.acceptMissingOr(PROTOCOL), NetworkRegistry.acceptMissingOr(PROTOCOL));

	private final int tilt;

	public ParasolTiltPayload(int tilt) {
		this.tilt = tilt;
	}

	public int tilt() {
		return tilt;
	}

	/** Registers the message; {@code handler} runs on the server thread for the sending player. */
	public static void register(BiConsumer<ParasolTiltPayload, ServerPlayerEntity> handler) {
		CHANNEL.registerMessage(0, ParasolTiltPayload.class, (message, buf) -> buf.writeVarInt(message.tilt()), buf -> new ParasolTiltPayload(buf.readVarInt()),
				(message, context) -> {
					ServerPlayerEntity player = context.get().getSender();
					context.get().enqueueWork(() -> {
						if (player != null) {
							handler.accept(message, player);
						}
					});
					context.get().setPacketHandled(true);
				});
	}
}
