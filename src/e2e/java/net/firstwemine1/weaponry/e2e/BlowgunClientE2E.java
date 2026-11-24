package net.firstwemine1.weaponry.e2e;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.blowgun.Blowgun;
import net.firstwemine1.weaponry.blowgun.BlowgunItem;
import net.firstwemine1.weaponry.blowgun.Dart;
import net.firstwemine1.weaponry.blowgun.DartType;
import net.firstwemine1.weaponry.client.blowgun.BlowgunClient;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraft.client.settings.PointOfView;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.world.Difficulty;
import net.minecraft.item.ItemStack;
import net.minecraft.world.GameRules;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * The blowgun in a real client: raise it with the use key, check the pose is on, take screenshots of it (front,
 * back, side, looking up, first person), then let go and check a dart leaves. Only active in
 * {@code ./gradlew runClientBlowgun}; exits with status 1 if a check fails. Screenshots land in
 * {@code build/run/clientBlowgun/screenshots}.
 */
public class BlowgunClientE2E {
	private static final int STEP_TIMEOUT = 600;

	private final Deque<Step> steps = new ArrayDeque<>();
	private final List<String> failures = new ArrayList<>();
	private Minecraft client;
	private int stepTicks;
	/** Every sound the client started, by id; and which recording each blowgun puff used. */
	private final List<String> heard = new ArrayList<>();
	private final List<String> puffs = new ArrayList<>();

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
		if (!Boolean.getBoolean("weaponry.blowgunE2E")) {
			return;
		}
		script();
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
		run("give the blowgun and darts", () -> withServer(player -> {
			player.inventory.clearContent();
			player.inventory.selected = 0;
			player.inventory.setItem(0, new ItemStack(Blowgun.ITEM));
			player.inventory.setItem(1, new ItemStack(Blowgun.dart(DartType.EMBER), 16));
			player.inventoryMenu.broadcastChanges();
		}));
		pause(30);

		// Test runs keep the game silent; the sound engine may skip silent sounds, so turn it up a little.
		run("listen to sounds", () -> {
			client.options.setSoundCategoryVolume(net.minecraft.util.SoundCategory.MASTER, 0.05f);
			client.getSoundManager().addListener((net.minecraft.client.audio.ISoundEventListener) (sound, events) -> {
				heard.add(sound.getLocation().toString());
				if (sound.getLocation().toString().equals("weaponry:item.blowgun.shoot")) {
					puffs.add(sound.getSound().getLocation().toString());
				}
			});
		});
		run("raise the blowgun", () -> hold(client.options.keyUse));
		pause(12);
		run("raised", () -> check(BlowgunClient.raised(client.player), "holding use raises the blowgun"));
		run("hide the HUD", () -> client.options.hideGui = true);
		shots("level", 0);
		shots("up", -35);
		run("first person", () -> {
			view(false, 0);
			client.options.setCameraType(PointOfView.FIRST_PERSON);
			// F1 (hidden HUD) also hides the first-person hand view, which is where the tube is drawn.
			client.options.hideGui = false;
		});
		pause(8);
		run("screenshot first person", () -> screenshot("blowgun-first-person"));
		run("first person looking up", () -> view(false, -30));
		pause(4);
		run("screenshot first person up", () -> screenshot("blowgun-first-person-up"));
		run("look level", () -> view(false, 0));
		pause(4);

		run("blow", () -> {
			heard.clear();
			release(client.options.keyUse);
		});
		pause(3);
		run("the puff", () -> check(heard.contains("weaponry:item.blowgun.shoot"), "blowing plays the puff, heard " + heard));
		run("a dart flew", () -> {
			ServerPlayerEntity player = serverPlayer();
			List<Dart> darts = player.getLevel().getEntitiesOfClass(Dart.class, new AxisAlignedBB(player.blockPosition()).inflate(30),
					dart -> dart.getOwner() == player);
			check(darts.size() == 1, "letting go blows one dart, found " + darts.size());
			check(player.inventory.countItem(Blowgun.dart(DartType.EMBER)) == 15, "one dart used");
			check(!BlowgunClient.raised(client.player), "the blowgun is lowered again");
		});
		run("HUD back", () -> client.options.hideGui = false);

		// ---- Choosing the dart: the R key, and the wheel while raised ----
		run("give venom darts too", () -> withServer(player -> {
			player.inventory.setItem(3, new ItemStack(Blowgun.dart(DartType.VENOM), 8));
			player.inventoryMenu.broadcastChanges();
		}));
		pause(10);
		run("press R", () -> KeyBinding.click(BlowgunClient.NEXT_DART.getDefaultKey()));
		pause(5);
		run("R loaded the next type", () -> check(BlowgunItem.selected(serverPlayer().getMainHandItem()) == DartType.VENOM,
				"R steps from the ember darts to the venom darts, loaded " + BlowgunItem.selected(serverPlayer().getMainHandItem())));
		run("raise", () -> hold(client.options.keyUse));
		pause(10);
		run("scroll down while raised", () -> scroll(-1));
		pause(5);
		run("the wheel loaded the next type", () -> {
			check(BlowgunItem.selected(serverPlayer().getMainHandItem()) == DartType.EMBER,
					"the wheel steps on to the ember darts, loaded " + BlowgunItem.selected(serverPlayer().getMainHandItem()));
			check(client.player.inventory.selected == 0, "the wheel didn't change the hotbar slot");
		});
		run("blow the loaded dart", () -> release(client.options.keyUse));
		pause(5);
		// A few more shots: the puff should come from different recordings, not always the same one.
		for (int i = 0; i < 8; i++) {
			run("raise again", () -> hold(client.options.keyUse));
			pause(10);
			run("blow again", () -> release(client.options.keyUse));
			pause(4);
		}
		run("the puffs vary", () -> check(new java.util.HashSet<>(puffs).size() >= 3,
				"the shots used several of the 11 recordings, used " + new java.util.TreeSet<>(puffs)));
		run("the loaded type was blown", () -> {
			check(serverPlayer().inventory.countItem(Blowgun.dart(DartType.EMBER)) == 14 - 8, "the ember darts were blown, left " + serverPlayer().inventory.countItem(Blowgun.dart(DartType.EMBER)));
			check(serverPlayer().inventory.countItem(Blowgun.dart(DartType.VENOM)) == 8, "the venom darts weren't touched");
		});
	}

	/** Third-person screenshots of the raised blowgun with the head at {@code pitch}: front, back and side. */
	private void shots(String name, float pitch) {
		run("front camera", () -> {
			view(false, pitch);
			client.options.setCameraType(PointOfView.THIRD_PERSON_FRONT);
		});
		pause(6);
		run("screenshot front", () -> screenshot("blowgun-" + name + "-front"));
		run("back camera", () -> client.options.setCameraType(PointOfView.THIRD_PERSON_BACK));
		pause(6);
		run("screenshot back", () -> screenshot("blowgun-" + name + "-back"));
		// Vanilla never draws the local player while the camera is on another entity, so the side view turns the
		// third-person camera 90 degrees and holds the body and head facing south for those frames.
		for (int i = 0; i < 8; i++) {
			run("hold the side view", () -> view(true, pitch));
		}
		run("screenshot side", () -> {
			screenshot("blowgun-" + name + "-side");
			view(true, pitch);
		});
		run("camera back", () -> view(false, pitch));
		pause(2);
	}

	/** Side: the camera looks west from the east while the body and head face south. Off: looking south. */
	private void view(boolean side, float pitch) {
		ClientPlayerEntity player = client.player;
		if (side) {
			client.options.setCameraType(PointOfView.THIRD_PERSON_BACK);
		}
		float yaw = side ? 90 : 0;
		player.yRot = yaw;
		player.yRotO = yaw;
		player.xRot = pitch;
		player.xRotO = pitch;
		player.yBodyRot = 0;
		player.yBodyRotO = 0;
		player.yHeadRot = 0;
		player.yHeadRotO = 0;
	}

	// ---- Scenery and runner ----

	// Also wait for the resource-loading overlay: on 1.20.1 the title screen is up before the models are loaded.
	private boolean openWorld() {
		if (!(client.screen instanceof MainMenuScreen) || client.getOverlay() != null) {
			return false;
		}
		GameRules rules = new GameRules();
		rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
		rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
		WorldSettings settings = new WorldSettings("blowgunE2E" + System.currentTimeMillis(), GameType.SURVIVAL, false, Difficulty.EASY, true, rules, net.minecraft.util.datafix.codec.DatapackCodec.DEFAULT);
		net.minecraft.util.registry.DynamicRegistries.Impl registries = net.minecraft.util.registry.DynamicRegistries.builtin();
		// Seed 1, so the range is over the same (warm, rainy) ground every run.
		client.createLevel(settings.levelName(), settings, registries, net.minecraft.world.gen.settings.DimensionGeneratorSettings.makeDefault(
				registries.registryOrThrow(net.minecraft.util.registry.Registry.DIMENSION_TYPE_REGISTRY),
				registries.registryOrThrow(net.minecraft.util.registry.Registry.BIOME_REGISTRY),
				registries.registryOrThrow(net.minecraft.util.registry.Registry.NOISE_GENERATOR_SETTINGS_REGISTRY)).withSeed(false, java.util.OptionalLong.of(1)));
		return true;
	}

	private void buildRange() {
		ServerPlayerEntity player = serverPlayer();
		ServerWorld level = player.getLevel();
		level.setDayTime(6000);
		BlockPos spawn = level.getSharedSpawnPos();
		BlockPos center = new BlockPos(spawn.getX(), 200, spawn.getZ());
		for (int x = -8; x <= 8; x++) {
			for (int z = -8; z <= 12; z++) {
				level.setBlockAndUpdate(center.offset(x, -1, z), Blocks.STONE.defaultBlockState());
			}
		}
		player.teleportTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
		player.connection.teleport(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 0, 0);
	}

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
			Weaponry.LOGGER.error("Blowgun E2E step {} threw", step.name(), e);
			fail(step.name() + " threw " + e);
			steps.poll();
			stepTicks = 0;
		}
	}

	private void finish() {
		if (failures.isEmpty()) {
			Weaponry.LOGGER.info("BLOWGUN E2E PASSED");
			client.stop();
		} else {
			failures.forEach(failure -> Weaponry.LOGGER.error("BLOWGUN E2E FAILURE: {}", failure));
			Weaponry.LOGGER.error("BLOWGUN E2E FAILED: {} checks", failures.size());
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

	/** One notch of the real mouse wheel, through MouseHandler.onScroll like a real scroll. */
	private void scroll(double notches) {
		try {
			java.lang.reflect.Method onScroll = net.minecraft.client.MouseHelper.class.getDeclaredMethod("onScroll", long.class, double.class, double.class);
			onScroll.setAccessible(true);
			onScroll.invoke(client.mouseHandler, client.getWindow().getWindow(), 0.0, notches);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private void hold(KeyBinding key) {
		KeyBinding.set(key.getDefaultKey(), true);
	}

	private void release(KeyBinding key) {
		KeyBinding.set(key.getDefaultKey(), false);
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
			Weaponry.LOGGER.error("BLOWGUN E2E FAILURE: {}", message);
			failures.add(message);
		}
	}

	private void fail(String message) {
		check(false, message);
	}
}
