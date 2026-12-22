package net.firstwemine1.weaponry.test;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.barricade.Barricade;
import net.firstwemine1.weaponry.barricade.BarricadeBlock;
import net.firstwemine1.weaponry.buckler.Buckler;
import net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise;
import net.firstwemine1.weaponry.chevaldefrise.ChevalDeFriseBlock;
import net.firstwemine1.weaponry.pavise.Pavise;
import net.firstwemine1.weaponry.pavise.PaviseBlock;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Hold the Line in a real client: screenshots of the placed pavise, barricade and cheval de frise from both sides,
 * and of the buckler raised in third person. Only active in {@code ./gradlew runClientHoldTheLine}; exits with
 * status 1 if a check fails. Screenshots land in {@code build/run/clientHoldTheLine/screenshots}.
 */
public class HoldTheLineClientE2E implements ClientModInitializer {
	private static final int STEP_TIMEOUT = 600;

	private final Deque<Step> steps = new ArrayDeque<>();
	private final List<String> failures = new ArrayList<>();
	private Minecraft client;
	private int stepTicks;
	private BlockPos center;

	private record Step(String name, BooleanSupplier done) {
	}

	@Override
	public void onInitializeClient() {
		if (!Boolean.getBoolean("weaponry.holdTheLineE2E")) {
			return;
		}
		script();
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			client = mc;
			tick();
		});
	}

	private void script() {
		step("open a world", this::openWorld);
		wait("the world to load", () -> client.player != null && client.level != null && client.gui.screen() == null
				&& client.getSingleplayerServer() != null && !client.getSingleplayerServer().getPlayerList().getPlayers().isEmpty());
		run("build the scene", this::buildScene);
		pause(40);
		run("hide the HUD", () -> hideHud(true));

		// From the player's side (south of the player, looking south): the backs.
		look("from behind", 0, 4, 0, 25);
		pause(20);
		run("screenshot behind", () -> screenshot("hold-the-line-behind"));
		// From the far side, looking north: the fronts.
		look("from the front", 0, 10, 180, 25);
		pause(20);
		run("screenshot front", () -> screenshot("hold-the-line-front"));
		// From the east, looking west along the line: the profiles (pavise prop, stakes).
		look("from the side", 9, 6, 90, 15);
		pause(20);
		run("screenshot side", () -> screenshot("hold-the-line-side"));
		look("close on the pavise", -3, 7, 145, 20);
		pause(20);
		run("screenshot pavise", () -> screenshot("hold-the-line-pavise"));
		look("close on the cheval de frise", 7, 3, 25, 35);
		pause(20);
		run("screenshot cheval", () -> screenshot("hold-the-line-cheval"));

		// The buckler, raised from the off hand, seen from the front.
		look("back to the start", 0, -4, 0, 0);
		pause(10);
		run("give the buckler", () -> withServer(player -> {
			player.getInventory().clearContent();
			player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Buckler.ITEM));
			player.inventoryMenu.broadcastChanges();
		}));
		pause(10);
		run("front camera", () -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		pause(6);
		run("raise the buckler", () -> hold(client.options.keyUse));
		pause(3);
		run("raised", () -> check(client.player.isUsingItem() && client.player.getUseItem().is(Buckler.ITEM),
				"holding use raises the buckler from the off hand"));
		run("screenshot buckler", () -> screenshot("hold-the-line-buckler"));
		run("let go", () -> release(client.options.keyUse));
		pause(5);
		run("lowered and cooling down", () -> {
			check(!client.player.isUsingItem(), "the buckler comes down");
			check(client.player.getCooldowns().isOnCooldown(Buckler.ITEM.getDefaultInstance()), "and cools down");
		});
	}

	/** Puts the player at (dx, dz) from the scene's centre, looking along {@code yaw} and down {@code pitch}. */
	private void look(String name, double dx, double dz, float yaw, float pitch) {
		run(name, () -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			withServer(player -> player.connection.teleport(center.getX() + 0.5 + dx, center.getY(), center.getZ() + 0.5 + dz, yaw, pitch));
		});
		pause(4);
		run(name + ": hold the view", () -> {
			LocalPlayer player = client.player;
			player.setYRot(yaw);
			player.yRotO = yaw;
			player.setXRot(pitch);
			player.xRotO = pitch;
		});
	}

	/**
	 * A line 5 blocks south of the start, everything facing south (away from the player): a pavise, a barricade, two
	 * chevaux de frise, and a second pavise facing east to show its prop side-on.
	 */
	private void buildScene() {
		ServerPlayer player = serverPlayer();
		ServerLevel level = player.level();
		// Game rules are per world now, so they are set once it is open.
		level.getGameRules().set(GameRules.SPAWN_MOBS, false, level.getServer());
		level.getGameRules().set(GameRules.ADVANCE_TIME, false, level.getServer());
		level.dimensionTypeRegistration().value().defaultClock()
				.ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, 6000));
		BlockPos spawn = player.blockPosition();
		center = new BlockPos(spawn.getX(), 200, spawn.getZ());
		for (int x = -12; x <= 12; x++) {
			for (int z = -8; z <= 16; z++) {
				level.setBlockAndUpdate(center.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
			}
		}
		BlockPos line = center.offset(0, 0, 5);
		pavise(level, line.offset(-5, 0, 0), Direction.SOUTH);
		pavise(level, line.offset(-5, 0, 3), Direction.EAST);
		BlockState barricade = Barricade.BLOCK.defaultBlockState().setValue(BarricadeBlock.FACING, Direction.SOUTH);
		for (BarricadeBlock.Part part : BarricadeBlock.Part.values()) {
			level.setBlock(BarricadeBlock.partPos(line, Direction.SOUTH, part), barricade.setValue(BarricadeBlock.PART, part), Block.UPDATE_ALL);
		}
		BlockState cheval = ChevalDeFrise.BLOCK.defaultBlockState().setValue(ChevalDeFriseBlock.FACING, Direction.SOUTH);
		level.setBlockAndUpdate(line.offset(4, 0, 0), cheval);
		level.setBlockAndUpdate(line.offset(5, 0, 0), cheval);
		level.setBlockAndUpdate(line.offset(5, 0, 3), cheval.setValue(ChevalDeFriseBlock.FACING, Direction.EAST));
		player.teleportTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
	}

	private static void pavise(ServerLevel level, BlockPos pos, Direction facing) {
		BlockState lower = Pavise.BLOCK.defaultBlockState().setValue(PaviseBlock.FACING, facing);
		level.setBlock(pos, lower, Block.UPDATE_ALL);
		level.setBlock(pos.above(), lower.setValue(PaviseBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
	}

	// ---- Scenery and runner ----

	private boolean openWorld() {
		if (!(client.gui.screen() instanceof TitleScreen)) {
			return false;
		}
		GameRules rules = new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures());
		rules.set(GameRules.SPAWN_MOBS, false, null);
		rules.set(GameRules.ADVANCE_TIME, false, null);
		LevelSettings settings = new LevelSettings("holdTheLineE2E" + System.currentTimeMillis(), GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.EASY, false, false), true, WorldDataConfiguration.DEFAULT);
		client.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(1, false, false),
				WorldPresets::createNormalWorldDimensions, client.gui.screen());
		return true;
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
			Weaponry.LOGGER.error("Hold the Line E2E step {} threw", step.name(), e);
			fail(step.name() + " threw " + e);
			steps.poll();
			stepTicks = 0;
		}
	}

	private void finish() {
		if (failures.isEmpty()) {
			Weaponry.LOGGER.info("HOLD THE LINE E2E PASSED");
			client.stop();
		} else {
			failures.forEach(failure -> Weaponry.LOGGER.error("HOLD THE LINE E2E FAILURE: {}", failure));
			Weaponry.LOGGER.error("HOLD THE LINE E2E FAILED: {} checks", failures.size());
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

	private void hold(KeyMapping key) {
		KeyMapping.set(key.getDefaultKey(), true);
	}

	private void release(KeyMapping key) {
		KeyMapping.set(key.getDefaultKey(), false);
	}

	private ServerPlayer serverPlayer() {
		return client.getSingleplayerServer().getPlayerList().getPlayers().get(0);
	}

	private void withServer(Consumer<ServerPlayer> action) {
		client.getSingleplayerServer().execute(() -> action.accept(serverPlayer()));
	}

	private void screenshot(String name) {
		Screenshot.grab(new File("."), name + ".png", client.gameRenderer.mainRenderTarget(), 1, message -> {
		});
	}

	/** The HUD is a toggle now, so this flips it only when it isn't already the wanted way. */
	private void hideHud(boolean hidden) {
		if (client.gui.hud.isHidden() != hidden) {
			client.gui.hud.toggle();
		}
	}

	private void check(boolean condition, String message) {
		if (!condition && !failures.contains(message)) {
			Weaponry.LOGGER.error("HOLD THE LINE E2E FAILURE: {}", message);
			failures.add(message);
		}
	}

	private void fail(String message) {
		check(false, message);
	}
}
