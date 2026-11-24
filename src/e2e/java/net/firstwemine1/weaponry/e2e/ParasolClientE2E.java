package net.firstwemine1.weaponry.e2e;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.client.parasol.ParasolClient;
import net.firstwemine1.weaponry.item.ModComponents;
import net.firstwemine1.weaponry.parasol.Parasol;
import net.firstwemine1.weaponry.parasol.ParasolItem;
import net.firstwemine1.weaponry.parasol.ParasolPoseData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraft.client.settings.PointOfView;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHelper;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.item.ItemModelsProperties;
import net.minecraft.client.audio.ISoundEventListener;
import net.minecraft.util.SoundCategory;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.world.Difficulty;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.merchant.villager.VillagerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.world.GameRules;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.vector.Vector3d;

/**
 * The parasol in a real client: open it with the use key, scroll the real mouse wheel through the tilts,
 * check the hitbox on both sides, shoot arrows at it from the front and behind, fold it with a melee hit and
 * drift down with it. Only active in {@code ./gradlew runClientParasol} (which opens a game window), where it
 * exits with status 1 if any check fails. Screenshots of the poses (front, back and from the side) land in
 * {@code build/run/clientParasol/screenshots}.
 */
public class ParasolClientE2E {
	private static final int STEP_TIMEOUT = 600;

	private final Deque<Step> steps = new ArrayDeque<>();
	private final List<String> failures = new ArrayList<>();
	private Minecraft client;
	private int stepTicks;
	/** Every sound the client started, by id. */
	private final List<String> heard = new ArrayList<>();
	/** Volumes of vanilla rain sounds started while the parasol is open. */
	private final List<Float> rainVolumes = new ArrayList<>();
	/** Frame-by-frame watch of the open parasol (see the Drift steps). */
	private boolean watching;
	private int frames;
	private int closedFrames;

	private static final class Step {
		private final String name;
		private final BooleanSupplier done;

		Step(String name, BooleanSupplier done) {
			this.name = name;
			this.done = done;
		}

		String name() {
			return name;
		}

		BooleanSupplier done() {
			return done;
		}
	}

	public void onInitializeClient() {
		if (!Boolean.getBoolean("weaponry.parasolE2E")) {
			return;
		}
		script();
		MinecraftForge.EVENT_BUS.addListener((RenderWorldLastEvent context) -> {
			if (watching && client != null && client.player != null) {
				ItemStack held = client.player.getMainHandItem();
				float open = ItemModelsProperties.getProperty(held.getItem(), ParasolItem.OPEN_ID).call(held, client.level, client.player);
				frames++;
				if (open != 1.0f || !Parasol.openIn(client.player, held)) {
					closedFrames++;
				}
			}
		});
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent tickEvent) -> {
			if (tickEvent.phase != TickEvent.Phase.END) {
				return;
			}
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			client = mc;
			tick();
		});
	}

	private void script() {
		step("open a world", this::openWorld);
		wait("the world to load", () -> client.player != null && client.level != null && client.screen == null
				&& client.getSingleplayerServer() != null && !client.getSingleplayerServer().getPlayerList().getPlayers().isEmpty());
		run("build the range", this::buildRange);
		// Test runs keep the game silent; the sound engine may skip silent sounds, so turn it up a little.
		run("listen to sounds", () -> {
			client.options.setSoundCategoryVolume(SoundCategory.MASTER, 0.05f);
			client.getSoundManager().addListener((ISoundEventListener) (sound, events) -> {
				heard.add(sound.getLocation().toString());
				if (sound.getLocation().getPath().startsWith("weather.rain") && Parasol.open(client.player)) {
					rainVolumes.add(sound.getVolume());
				}
			});
		});
		give();
		pause(30);
		run("control: standing hitbox", () -> check(near(client.player.getBbHeight(), 1.8f), "standing hitbox 1.8, was " + client.player.getBbHeight()));
		run("tooltip", () -> check(tooltip().contains("Canopy (hold use):") && tooltip().contains("Tilt (scroll while open):")
				&& tooltip().contains("Drift (hold use while falling):") && tooltip().contains("Folded:"), "tooltip names every ability:\n" + tooltip()));

		// ---- Camera: third person while the canopy is up, unless turned off ----
		run("first person", () -> client.options.setCameraType(PointOfView.FIRST_PERSON));
		run("open for the camera check", () -> {
			heard.clear();
			hold(client.options.keyUse);
		});
		pause(10);
		run("opening sound", () -> check(heard.contains("weaponry:item.parasol.open"), "opening the parasol plays its sound, heard " + heard));
		run("camera moved behind", () -> check(client.options.getCameraType() == PointOfView.THIRD_PERSON_BACK,
				"opening the canopy switches to third person, camera " + client.options.getCameraType()));
		run("close", () -> release(client.options.keyUse));
		pause(10);
		run("camera back", () -> check(client.options.getCameraType() == PointOfView.FIRST_PERSON,
				"closing it switches back to first person, camera " + client.options.getCameraType()));
		run("turn the setting off", () -> Weaponry.config().parasolThirdPerson = false);
		run("open with the setting off", () -> hold(client.options.keyUse));
		pause(10);
		run("camera stays", () -> check(Parasol.canopy(client.player) && client.options.getCameraType() == PointOfView.FIRST_PERSON,
				"with parasolThirdPerson off the camera stays in first person, camera " + client.options.getCameraType()));
		run("close again", () -> release(client.options.keyUse));
		pause(10);
		run("turn the setting back on", () -> Weaponry.config().parasolThirdPerson = true);
		run("third person kept: start in third person", () -> client.options.setCameraType(PointOfView.THIRD_PERSON_FRONT));
		run("open in third person", () -> hold(client.options.keyUse));
		pause(10);
		run("close from third person", () -> release(client.options.keyUse));
		pause(10);
		run("a camera the player chose stays", () -> check(client.options.getCameraType() == PointOfView.THIRD_PERSON_FRONT,
				"opening and closing in third person leaves the camera alone, camera " + client.options.getCameraType()));
		run("first person again", () -> client.options.setCameraType(PointOfView.FIRST_PERSON));

		// ---- Rain on the parasol ----
		run("start rain", () -> withServer(player -> player.getLevel().setWeatherParameters(0, 6000, true, false)));
		wait("control: rain falling on the player", () -> client.level.isRainingAt(client.player.blockPosition().above(2)));
		run("control: no rain loop while it's shut", () -> check(!ParasolClient.rainPlaying(client.player), "no rain sound while the parasol is shut"));
		wait("control: vanilla rain sounds play", () -> heard.stream().anyMatch(id -> id.startsWith("minecraft:weather.rain")));
		run("open in the rain", () -> {
			heard.clear();
			rainVolumes.clear();
			hold(client.options.keyUse);
		});
		pause(60);
		run("surrounding rain quieter", () -> {
			check(!rainVolumes.isEmpty(), "control: vanilla rain sounds played while the parasol was open");
			// Vanilla plays surrounding rain at 0.2 (0.1 overhead); under the parasol it should be scaled down.
			check(rainVolumes.stream().noneMatch(v -> v > 0.2f * 0.31f), "surrounding rain is turned down under the parasol, volumes " + rainVolumes);
		});
		run("rain on the parasol", () -> {
			check(ParasolClient.rainPlaying(client.player), "the rain loop plays on the open parasol in the rain");
			check(heard.contains("weaponry:item.parasol.rain"), "the rain sound started, heard " + heard);
		});
		run("close in the rain", () -> release(client.options.keyUse));
		pause(20);
		run("rain loop stops", () -> check(!ParasolClient.rainPlaying(client.player), "the rain loop fades out once the parasol is shut"));
		run("clear the weather", () -> withServer(player -> player.getLevel().setWeatherParameters(6000, 0, false, false)));
		wait("rain gone", () -> !client.level.isRaining());

		// ---- Canopy ----
		run("open the parasol", () -> hold(client.options.keyUse));
		pause(15);
		run("canopy up", () -> {
			check(Parasol.canopy(client.player), "client: canopy up while holding use on the ground");
			check(Parasol.canopy(serverPlayer()), "server: canopy up");
			check(near(client.player.getBbHeight(), 1.1f), "client hitbox 1.1 at the default tilt, was " + client.player.getBbHeight());
			check(near(serverPlayer().getBbHeight(), 1.1f), "server hitbox 1.1 at the default tilt, was " + serverPlayer().getBbHeight());
			check(tilt() == ParasolPoseData.DEFAULT, "opens at the default tilt, was " + tilt());
		});
		shots("default");

		// ---- Tilt with the mouse wheel ----
		for (int i = 0; i < 20; i++) {
			run("scroll back", () -> scroll(-1));
			pause(2);
		}
		pause(10);
		run("back limit", () -> {
			check(tilt() == ParasolPoseData.BACK, "server tilt clamps at the back limit " + ParasolPoseData.BACK + ", was " + tilt());
			check(client.player.inventory.selected == 0, "scrolling didn't change the hotbar slot");
			check(near(client.player.getBbHeight(), 1.5f), "client hitbox 1.5 at the back limit, was " + client.player.getBbHeight());
			check(near(serverPlayer().getBbHeight(), 1.5f), "server hitbox 1.5 at the back limit, was " + serverPlayer().getBbHeight());
		});
		shots("back");
		atCanopy("at the back limit");
		for (int i = 0; i < 25; i++) {
			run("scroll forward", () -> scroll(1));
			pause(2);
		}
		pause(10);
		run("front limit", () -> check(tilt() == ParasolPoseData.FRONT, "server tilt clamps at the front limit " + ParasolPoseData.FRONT + ", was " + tilt()));
		shots("front");
		for (int i = 0; i < 4; i++) {
			run("scroll back", () -> scroll(-1));
			pause(2);
		}
		pause(10);
		run("default again", () -> check(tilt() == ParasolPoseData.DEFAULT, "back at the default, was " + tilt()));

		// ---- Arrows at the default tilt ----
		atCanopy("at the default tilt");
		arrow("from the front and above", new Vector3d(0, 3.0, 6), new Vector3d(0, 0.9, 0), false);
		arrow("level from the front", new Vector3d(0, 0.95, 5), new Vector3d(0, 0.95, 0), false);
		arrow("control: level from behind", new Vector3d(0, 0.8, -5), new Vector3d(0, 0.8, 0), true);

		// ---- Folded by a melee hit ----
		run("a villager swings at the player", () -> withServer(player -> {
			VillagerEntity villager = EntityType.VILLAGER.create(player.getLevel());
			villager.moveTo(player.getX() + 1, player.getY(), player.getZ());
			player.getLevel().addFreshEntity(villager);
			player.hurt(net.minecraft.util.DamageSource.mobAttack(villager), 1.0f);
			villager.remove();
		}));
		pause(5);
		run("folded", () -> {
			check(!Parasol.open(serverPlayer()), "server: a melee hit snaps the parasol shut");
			check(!Parasol.open(client.player), "client: the parasol is shut");
			check(client.player.getCooldowns().isOnCooldown(Parasol.ITEM), "the parasol is on cooldown after folding");
			check(near(client.player.getBbHeight(), 1.8f), "hitbox back to standing, was " + client.player.getBbHeight());
		});
		run("let go of use", () -> release(client.options.keyUse));
		pause(40);

		// ---- Drift ----
		run("control: a 12 block fall without the parasol", () -> withServer(player -> {
			player.setHealth(player.getMaxHealth());
			player.teleportTo(player.getX(), player.getY() + 12, player.getZ());
		}));
		wait("land", () -> client.player.isOnGround() && client.player.getDeltaMovement().y > -0.1);
		pause(10);
		run("control: the fall hurt", () -> check(serverPlayer().getHealth() < serverPlayer().getMaxHealth(), "control: a 12 block fall does damage"));
		run("heal and go up 20 blocks", () -> withServer(player -> {
			player.setHealth(player.getMaxHealth());
			player.teleportTo(player.getX(), player.getY() + 20, player.getZ());
		}));
		pause(3);
		run("open the parasol in the air", () -> hold(client.options.keyUse));
		pause(10);
		double[] height = new double[1];
		run("drifting", () -> {
			check(Parasol.drifting(client.player), "client: drifting");
			height[0] = client.player.getY();
		});
		// Drift costs durability every second; the server's updated stack must not make the parasol flicker shut.
		// Checked every rendered frame: the flicker shows between ticks, after the new stack arrives.
		int[] durability = new int[1];
		run("watch the parasol stay open", () -> {
			durability[0] = client.player.getMainHandItem().getDamageValue();
			frames = 0;
			closedFrames = 0;
			watching = true;
		});
		pause(30);
		run("no flicker", () -> {
			watching = false;
			check(client.player.getMainHandItem().getDamageValue() > durability[0], "control: drift cost durability during the watch");
			check(frames > 30, "control: frames were checked, " + frames);
			check(closedFrames == 0, "the parasol stays open (sprite and hand) through durability updates, closed on "
					+ closedFrames + " of " + frames + " frames");
			height[0] = client.player.getY();
		});
		pause(10);
		run("drift speed", () -> {
			double fell = height[0] - client.player.getY();
			check(fell > 0.5 && fell <= 11 * Parasol.DRIFT_FALL + 0.05, "falls about 0.1 blocks a tick: 11 ticks fell " + fell);
		});
		run("third person for drift", () -> client.options.setCameraType(PointOfView.THIRD_PERSON_FRONT));
		pause(5);
		run("screenshot drift", () -> screenshot("parasol-drift"));
		wait("land under the parasol", () -> client.player.isOnGround());
		pause(10);
		run("no fall damage", () -> check(serverPlayer().getHealth() == serverPlayer().getMaxHealth(), "landing under the parasol does no damage, health "
				+ serverPlayer().getHealth()));
		run("let go", () -> release(client.options.keyUse));
		run("first person", () -> client.options.setCameraType(PointOfView.FIRST_PERSON));
	}

	/** Third-person screenshots from the front, the back and the side. */
	private void shots(String name) {
		run("hide the HUD", () -> client.options.hideGui = true);
		run("front camera", () -> client.options.setCameraType(PointOfView.THIRD_PERSON_FRONT));
		pause(8);
		run("screenshot front", () -> screenshot("parasol-" + name + "-front"));
		run("back camera", () -> client.options.setCameraType(PointOfView.THIRD_PERSON_BACK));
		pause(8);
		run("screenshot back", () -> screenshot("parasol-" + name + "-back"));
		// Vanilla never draws the local player while the camera is on another entity, so the side view turns the
		// third-person camera 90 degrees and holds the body and head facing south for those frames.
		run("side camera", () -> sideView(true));
		for (int i = 0; i < 8; i++) {
			run("hold the side view", () -> sideView(true));
		}
		run("screenshot side", () -> {
			screenshot("parasol-" + name + "-side");
			sideView(true);
		});
		run("camera back", () -> {
			sideView(false);
			client.options.setCameraType(PointOfView.FIRST_PERSON);
			client.options.hideGui = false;
		});
		pause(4);
	}

	/**
	 * Side view: the camera looks west from behind (so from the east), while the body and head keep facing south.
	 * Off: looking south again.
	 */
	private void sideView(boolean on) {
		ClientPlayerEntity player = client.player;
		if (on) {
			client.options.setCameraType(PointOfView.THIRD_PERSON_BACK);
		}
		float view = on ? 90 : 0;
		player.yRot = view;
		player.yRotO = view;
		player.xRot = on ? 12 : 0;
		player.xRotO = player.xRot;
		player.yBodyRot = 0;
		player.yBodyRotO = 0;
		player.yHeadRot = 0;
		player.yHeadRotO = 0;
	}

	/** Fires an arrow straight down onto the canopy, through its centre toward the player, using the server's geometry. */
	private void atCanopy(String name) {
		Vector3d[] aim = new Vector3d[2];
		run("find the canopy " + name, () -> withServer(player -> {
			Vector3d[] disc = Parasol.disc(player);
			aim[0] = disc[0].add(disc[1].scale(5)).subtract(player.position());
			aim[1] = disc[0].subtract(disc[1].scale(1)).subtract(player.position());
		}));
		pause(2);
		step("shoot straight at the canopy " + name, () -> {
			arrowNow(aim[0], aim[1]);
			return true;
		});
		arrowResult("straight at the canopy " + name, false);
	}

	/**
	 * Fires an arrow from {@code from} at {@code to} (both relative to the player's feet; the player faces +Z), and
	 * checks whether it hurt.
	 */
	private void arrow(String name, Vector3d from, Vector3d to, boolean shouldHit) {
		run("shoot " + name, () -> arrowNow(from, to));
		arrowResult(name, shouldHit);
	}

	private final int[] durability = new int[1];

	private void arrowNow(Vector3d from, Vector3d to) {
		withServer(player -> {
			player.setHealth(player.getMaxHealth());
			durability[0] = Parasol.openStack(player).getDamageValue();
			Vector3d feet = player.position();
			Vector3d start = feet.add(from);
			Vector3d dir = feet.add(to).subtract(start);
			ArrowEntity arrow = new ArrowEntity(player.getLevel(), start.x, start.y, start.z);
			arrow.shoot(dir.x, dir.y, dir.z, 3.0f, 0);
			player.getLevel().addFreshEntity(arrow);
		});
	}

	private void arrowResult(String name, boolean shouldHit) {
		pause(25);
		run("result: " + name, () -> {
			ServerPlayerEntity player = serverPlayer();
			boolean hurt = player.getHealth() < player.getMaxHealth();
			if (shouldHit) {
				check(hurt, "an arrow " + name + " gets under the canopy and hits");
			} else {
				check(!hurt, "an arrow " + name + " bounces off the canopy, health " + player.getHealth());
				check(Parasol.openStack(player).getDamageValue() > durability[0], "blocking the arrow " + name + " cost durability");
			}
		});
		pause(15);
	}

	// ---- Scenery ----

	// Also wait for the resource-loading overlay: on 1.20.1 the title screen is up before the models are loaded.
	private boolean openWorld() {
		if (!(client.screen instanceof MainMenuScreen) || client.getOverlay() != null) {
			return false;
		}
		GameRules rules = new GameRules();
		rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
		rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
		WorldSettings settings = new WorldSettings("parasolE2E" + System.currentTimeMillis(), GameType.SURVIVAL, false, Difficulty.EASY, true, rules, net.minecraft.util.datafix.codec.DatapackCodec.DEFAULT);
		net.minecraft.util.registry.DynamicRegistries.Impl registries = net.minecraft.util.registry.DynamicRegistries.builtin();
		// Seed 1, so the range is over the same (warm, rainy) ground every run.
		client.createLevel(settings.levelName(), settings, registries, net.minecraft.world.gen.settings.DimensionGeneratorSettings.makeDefault(
				registries.registryOrThrow(net.minecraft.util.registry.Registry.DIMENSION_TYPE_REGISTRY),
				registries.registryOrThrow(net.minecraft.util.registry.Registry.BIOME_REGISTRY),
				registries.registryOrThrow(net.minecraft.util.registry.Registry.NOISE_GENERATOR_SETTINGS_REGISTRY)).withSeed(false, java.util.OptionalLong.of(1)));
		return true;
	}

	/** A stone floor high above the terrain, with the player facing south. */
	private void buildRange() {
		ServerPlayerEntity player = serverPlayer();
		ServerWorld level = player.getLevel();
		level.setDayTime(6000);
		BlockPos spawn = level.getSharedSpawnPos();
		BlockPos center = new BlockPos(spawn.getX(), 200, spawn.getZ());
		for (int x = -8; x <= 8; x++) {
			for (int z = -8; z <= 8; z++) {
				level.setBlockAndUpdate(center.offset(x, -1, z), Blocks.STONE.defaultBlockState());
			}
		}
		player.teleportTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
		player.connection.teleport(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 0, 0);
	}

	private void give() {
		run("give the parasol", () -> withServer(player -> {
			player.inventory.clearContent();
			player.inventory.selected = 0;
			player.inventory.setItem(0, new ItemStack(Parasol.ITEM));
			player.inventory.setItem(1, new ItemStack(Items.TORCH));
			player.inventoryMenu.broadcastChanges();
		}));
	}

	// ---- Runner ----

	private void tick() {
		Step step = steps.peek();
		if (step == null) {
			finish();
			return;
		}
		stepTicks++;
		try {
			if (step.done().getAsBoolean()) {
				steps.poll();
				stepTicks = 0;
			} else if (stepTicks > STEP_TIMEOUT) {
				fail("timed out: " + step.name());
				steps.poll();
				stepTicks = 0;
			}
		} catch (RuntimeException e) {
			Weaponry.LOGGER.error("Parasol E2E step {} threw", step.name(), e);
			fail(step.name() + " threw " + e);
			steps.poll();
			stepTicks = 0;
		}
	}

	private void finish() {
		if (failures.isEmpty()) {
			Weaponry.LOGGER.info("PARASOL E2E PASSED");
			client.stop();
		} else {
			failures.forEach(failure -> Weaponry.LOGGER.error("PARASOL E2E FAILURE: {}", failure));
			Weaponry.LOGGER.error("PARASOL E2E FAILED: {} checks", failures.size());
			Runtime.getRuntime().halt(1);
		}
	}

	private void step(String name, BooleanSupplier done) {
		steps.add(new Step(name, done));
	}

	private void wait(String name, BooleanSupplier condition) {
		step(name, condition);
	}

	private void run(String name, Runnable action) {
		step(name, () -> {
			action.run();
			return true;
		});
	}

	private void pause(int ticks) {
		int[] left = {ticks};
		step("wait " + ticks + " ticks", () -> --left[0] <= 0);
	}

	// ---- Input and state ----

	private void hold(KeyBinding key) {
		KeyBinding.set(key.getDefaultKey(), true);
	}

	private void release(KeyBinding key) {
		KeyBinding.set(key.getDefaultKey(), false);
	}

	/** One notch of the real mouse wheel, through MouseHelper.onScroll like a real scroll. */
	private void scroll(double notches) {
		try {
			Method onScroll = MouseHelper.class.getDeclaredMethod("onScroll", long.class, double.class, double.class);
			onScroll.setAccessible(true);
			onScroll.invoke(client.mouseHandler, client.getWindow().getWindow(), 0.0, notches);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private int tilt() {
		return ModComponents.getOrDefault(serverPlayer().getMainHandItem(), ModComponents.PARASOL_TILT, -1);
	}

	private String tooltip() {
		ItemStack stack = client.player.getMainHandItem();
		StringBuilder text = new StringBuilder();
		for (ITextComponent line : stack.getTooltipLines(client.player, ITooltipFlag.TooltipFlags.NORMAL)) {
			text.append(line.getString()).append('\n');
		}
		return text.toString();
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.02f;
	}

	private ServerPlayerEntity serverPlayer() {
		return client.getSingleplayerServer().getPlayerList().getPlayers().get(0);
	}

	private void withServer(Consumer<ServerPlayerEntity> action) {
		client.getSingleplayerServer().execute(() -> action.accept(serverPlayer()));
	}

	private void screenshot(String name) {
		ScreenShotHelper.grab(new File("."), name + ".png", client.getWindow().getWidth(), client.getWindow().getHeight(), client.getMainRenderTarget(), message -> {
		});
	}

	private void check(boolean condition, String message) {
		if (!condition && !failures.contains(message)) {
			Weaponry.LOGGER.error("PARASOL E2E FAILURE: {}", message);
			failures.add(message);
		}
	}

	private void fail(String message) {
		check(false, message);
	}
}
