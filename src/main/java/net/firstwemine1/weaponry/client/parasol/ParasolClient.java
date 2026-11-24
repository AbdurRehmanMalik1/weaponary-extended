package net.firstwemine1.weaponry.client.parasol;

import java.util.HashMap;
import java.util.Map;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.ModComponents;
import net.firstwemine1.weaponry.parasol.Parasol;
import net.firstwemine1.weaponry.parasol.ParasolItem;
import net.firstwemine1.weaponry.parasol.ParasolPoseData;
import net.firstwemine1.weaponry.parasol.ParasolTiltPayload;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The parasol on the client: the canopy layer on players, the open sprite, the mouse wheel tilt, and the
 * tilt each player is drawn at. The drawn tilt eases toward the real one, so a scroll notch glides.
 */
public final class ParasolClient {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(Weaponry.id("parasol_canopy"), "main");
	public static final ResourceLocation TEXTURE = Weaponry.id("textures/entity/parasol_canopy.png");
	/** Share of the way to the target tilt covered each tick. */
	private static final float EASE = 0.5f;
	/** Per player entity id: drawn tilt last tick, drawn tilt this tick. */
	private static final Map<Integer, float[]> DRAWN = new HashMap<>();
	/** The rain sound playing on each player's parasol, by entity id. */
	private static final Map<Integer, ParasolRainSound> RAIN = new HashMap<>();
	/** Whether the parasol moved the camera to third person, so closing it should move it back. */
	private static boolean cameraSwitched;

	private ParasolClient() {
	}

	public static void register(IEventBus modBus) {
		modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(LAYER, ParasolCanopyModel::createLayer));
		modBus.addListener((EntityRenderersEvent.AddLayers event) -> {
			for (String skin : event.getSkins()) {
				if (event.getSkin(skin) instanceof PlayerRenderer player) {
					player.addLayer(new ParasolLayer(player, event.getEntityModels()));
				}
			}
		});
		// The item property map isn't thread-safe, so register on the main thread.
		modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> ItemProperties.register(Parasol.ITEM, ParasolItem.OPEN_ID,
				(stack, level, entity, seed) -> entity != null && Parasol.openIn(entity, stack) ? 1.0f : 0.0f)));
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END) {
				tick(Minecraft.getInstance());
			}
		});
		// The mouse wheel, instead of changing the hotbar slot: with the canopy up it tilts the parasol; with the
		// blowgun raised it loads the next dart type.
		MinecraftForge.EVENT_BUS.addListener((InputEvent.MouseScrollingEvent event) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.screen == null && client.player != null && !client.player.isSpectator()
					&& (scroll(event.getScrollDelta()) || net.firstwemine1.weaponry.client.blowgun.BlowgunClient.scroll(event.getScrollDelta()))) {
				event.setCanceled(true);
			}
		});
		// While rain falls on your own open parasol, the surrounding rain is quieter, so the rain on the canopy stands out.
		MinecraftForge.EVENT_BUS.addListener((PlaySoundEvent event) -> {
			var player = Minecraft.getInstance().player;
			if (event.getSound() != null && event.getSound().getLocation().getPath().startsWith("weather.rain")
					&& player != null && ParasolRainSound.wanted(player)) {
				event.setSound(new QuieterSound(event.getSound(), ParasolRainSound.SURROUNDING_RAIN));
			}
		});
	}

	private static void tick(Minecraft client) {
		if (client.level == null) {
			DRAWN.clear();
			RAIN.clear();
			return;
		}
		for (AbstractClientPlayer player : client.level.players()) {
			float target = target(player);
			float[] drawn = DRAWN.computeIfAbsent(player.getId(), id -> new float[] {target, target});
			drawn[0] = drawn[1];
			drawn[1] += (target - drawn[1]) * EASE;
			if (Math.abs(target - drawn[1]) < 0.05f) {
				drawn[1] = target;
			}
		}
		DRAWN.keySet().removeIf(id -> client.level.getEntity(id) == null);
		rain(client);

		LocalPlayer player = client.player;
		camera(client, player);

		// Folded by a melee hit: the server put the parasol on cooldown, so let go of use here too.
		if (player != null && Parasol.open(player) && player.getCooldowns().isOnCooldown(Parasol.ITEM) && client.gameMode != null) {
			client.gameMode.releaseUsingItem(player);
		}
	}

	/**
	 * Opening the canopy in first person moves the camera behind the player, so they see the canopy and what it
	 * covers ({@code parasolThirdPerson} in config/weaponry.json). Closing it moves the camera back, but only if
	 * the parasol moved it and the player hasn't changed it since.
	 */
	private static void camera(Minecraft client, LocalPlayer player) {
		if (player == null) {
			cameraSwitched = false;
			return;
		}
		if (!cameraSwitched && Weaponry.config().parasolThirdPerson && Parasol.canopy(player)
				&& client.options.getCameraType() == CameraType.FIRST_PERSON) {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			cameraSwitched = true;
		} else if (cameraSwitched && !Parasol.open(player)) {
			if (client.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
				client.options.setCameraType(CameraType.FIRST_PERSON);
			}
			cameraSwitched = false;
		}
	}

	/** Starts the rain loop on any player whose open parasol is being rained on; the sound fades itself out. */
	private static void rain(Minecraft client) {
		RAIN.values().removeIf(ParasolRainSound::isStopped);
		for (AbstractClientPlayer player : client.level.players()) {
			if (!RAIN.containsKey(player.getId()) && ParasolRainSound.wanted(player)) {
				ParasolRainSound sound = new ParasolRainSound(player);
				RAIN.put(player.getId(), sound);
				client.getSoundManager().play(sound);
			}
		}
	}

	/** Whether the rain loop is playing on this player's parasol. */
	public static boolean rainPlaying(LivingEntity entity) {
		ParasolRainSound sound = RAIN.get(entity.getId());
		return sound != null && !sound.isStopped();
	}

	private static float target(LivingEntity entity) {
		return Parasol.open(entity) ? Parasol.tilt(Parasol.openStack(entity)) : ParasolPoseData.DEFAULT;
	}

	/** The tilt to draw this entity at, between ticks. */
	public static float drawnTilt(LivingEntity entity, float partialTick) {
		float[] drawn = DRAWN.get(entity.getId());
		return drawn == null ? target(entity) : Mth.lerp(partialTick, drawn[0], drawn[1]);
	}

	/**
	 * A mouse wheel notch with the canopy up tips the parasol one step (wheel up: forward) instead of changing
	 * the hotbar slot. Returns whether the scroll was used.
	 */
	public static boolean scroll(double amount) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || amount == 0 || !Parasol.canopy(player)) {
			return false;
		}
		ItemStack stack = Parasol.openStack(player);
		int tilt = Parasol.clamp(Parasol.tilt(stack) - (int) Math.signum(amount) * ParasolPoseData.STEP);
		if (tilt != Parasol.tilt(stack)) {
			ModComponents.set(stack, ModComponents.PARASOL_TILT, tilt);
			if (Minecraft.getInstance().getConnection() != null) {
				ParasolTiltPayload.CHANNEL.sendToServer(new ParasolTiltPayload(tilt));
			}
		}
		return true;
	}
}
