package net.firstwemine1.weaponry.blowgun;

import java.util.function.BiConsumer;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Client to server: step the held blowgun's loaded dart to the next (+1) or previous (-1) type the player has. */
public record SelectDartPayload(int step) {
	private static final String PROTOCOL = "1";
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Weaponry.id("select_dart"), () -> PROTOCOL,
			NetworkRegistry.acceptMissingOr(PROTOCOL), NetworkRegistry.acceptMissingOr(PROTOCOL));

	/** Registers the message; {@code handler} runs on the server thread for the sending player. */
	public static void register(BiConsumer<SelectDartPayload, ServerPlayer> handler) {
		CHANNEL.registerMessage(0, SelectDartPayload.class, (message, buf) -> buf.writeVarInt(message.step()), buf -> new SelectDartPayload(buf.readVarInt()),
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
