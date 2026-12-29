package net.firstwemine1.weaponry.e2e;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Starts the parasol, blowgun, Hold the Line and rope dart client checks. Each does nothing unless its run asks for it
 * ({@code -Dweaponry.parasolE2E=true}, {@code -Dweaponry.blowgunE2E=true}, {@code -Dweaponry.holdTheLineE2E=true}):
 * ./gradlew runClientParasol, runClientBlowgun, runClientHoldTheLine, runClientRopeDart.
 */
@EventBusSubscriber(modid = "weaponry", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class NewItemsE2EHook {
	private NewItemsE2EHook() {
	}

	@SubscribeEvent
	public static void onClientSetup(FMLClientSetupEvent event) {
		new ParasolClientE2E().onInitializeClient();
		new BlowgunClientE2E().onInitializeClient();
		new HoldTheLineClientE2E().onInitializeClient();
		new RopeDartClientE2E().onInitializeClient();
	}
}
