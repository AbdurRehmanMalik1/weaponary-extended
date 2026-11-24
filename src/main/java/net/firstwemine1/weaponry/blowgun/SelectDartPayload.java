package net.firstwemine1.weaponry.blowgun;

import java.util.function.BiConsumer;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.simple.SimpleChannel;

/** Client to server: step the held blowgun's loaded dart to the next (+1) or previous (-1) type the player has. */
public final class SelectDartPayload {
	private static final String PROTOCOL = "1";
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Weaponry.id("select_dart"), () -> PROTOCOL,
			NetworkRegistry.acceptMissingOr(PROTOCOL), NetworkRegistry.acceptMissingOr(PROTOCOL));

	private final int step;

	public SelectDartPayload(int step) {
		this.step = step;
	}

	public int step() {
		return step;
	}

	/** Registers the message; {@code handler} runs on the server thread for the sending player. */
	public static void register(BiConsumer<SelectDartPayload, ServerPlayerEntity> handler) {
		CHANNEL.registerMessage(0, SelectDartPayload.class, (message, buf) -> buf.writeVarInt(message.step()), buf -> new SelectDartPayload(buf.readVarInt()),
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
