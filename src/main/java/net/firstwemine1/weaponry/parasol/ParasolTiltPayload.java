package net.firstwemine1.weaponry.parasol;

import java.util.function.BiConsumer;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Client to server, when the player scrolls with the parasol open: the tilt they want, in degrees. */
public record ParasolTiltPayload(int tilt) {
	private static final String PROTOCOL = "1";
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Weaponry.id("parasol_tilt"), () -> PROTOCOL,
			NetworkRegistry.acceptMissingOr(PROTOCOL), NetworkRegistry.acceptMissingOr(PROTOCOL));

	/** Registers the message; {@code handler} runs on the server thread for the sending player. */
	public static void register(BiConsumer<ParasolTiltPayload, ServerPlayer> handler) {
		CHANNEL.registerMessage(0, ParasolTiltPayload.class, (message, buf) -> buf.writeVarInt(message.tilt()), buf -> new ParasolTiltPayload(buf.readVarInt()),
				(message, context) -> {
					ServerPlayer player = context.get().getSender();
					context.get().enqueueWork(() -> {
						if (player != null) {
							handler.accept(message, player);
						}
					});
					context.get().setPacketHandled(true);
				});
	}
}
