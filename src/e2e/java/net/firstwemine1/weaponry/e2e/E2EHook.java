package net.firstwemine1.weaponry.e2e;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Feeds client ticks to {@link MeleeClientE2E}, only when the game runs with {@code -Dweaponry.clientE2E=true}. */
@Mod.EventBusSubscriber(modid = "weaponry", value = Dist.CLIENT)
public final class E2EHook {
	private static MeleeClientE2E test;

	private E2EHook() {
	}

	@SubscribeEvent
	public static void onClientTick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("weaponry.clientE2E")) {
			return;
		}
		if (test == null) {
			test = new MeleeClientE2E();
		}
		test.tick(Minecraft.getInstance());
	}
}
