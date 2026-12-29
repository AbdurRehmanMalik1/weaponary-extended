package net.firstwemine1.weaponry.e2e;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Starts the parasol, blowgun, Hold the Line and rope dart client checks. Each does nothing unless its run asks for it
 * ({@code -Dweaponry.parasolE2E=true}, {@code -Dweaponry.blowgunE2E=true}, {@code -Dweaponry.holdTheLineE2E=true},
 * {@code -Dweaponry.ropeDartE2E=true}):
 * ./gradlew runClientParasol, runClientBlowgun, runClientHoldTheLine, runClientRopeDart.
 */
@Mod.EventBusSubscriber(modid = "weaponry", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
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
