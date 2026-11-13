package net.firstwemine1.weaponry.e2e;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Feeds client ticks to {@link MeleeClientE2E}, only when the game runs with {@code -Dweaponry.clientE2E=true}. */
@EventBusSubscriber(modid = "weaponry", value = Dist.CLIENT)
public final class E2EHook {
	private static MeleeClientE2E test;

	private E2EHook() {
	}

	@SubscribeEvent
	public static void onClientTick(ClientTickEvent.Post event) {
		if (!Boolean.getBoolean("weaponry.clientE2E")) {
			return;
		}
		if (test == null) {
			test = new MeleeClientE2E();
		}
		test.tick(Minecraft.getInstance());
	}
}
