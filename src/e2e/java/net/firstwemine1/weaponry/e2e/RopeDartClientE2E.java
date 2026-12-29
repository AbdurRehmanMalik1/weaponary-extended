package net.firstwemine1.weaponry.e2e;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.enchantment.ModEnchantments;
import net.firstwemine1.weaponry.entity.RopeDart;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponMaterial;
import net.firstwemine1.weaponry.item.WeaponType;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * The rope dart's Longline and Quick Reel in a real client, where the thrower's own movement on the rope runs: throws
 * it at a ceiling with the keys, climbs, lowers and reels in, and checks the speeds. Only active in
 * {@code ./gradlew runClientRopeDart}; exits with status 1 if a check fails.
 */
public class RopeDartClientE2E {
	private static final int STEP_TIMEOUT = 600;
	/** Long enough to average out the rope's small bounce when a climb starts. */
	private static final int CLIMB_TICKS = 35;
	private static final int LOWER_TICKS = 20;

	private final Deque<Step> steps = new ArrayDeque<>();
	private final List<String> failures = new ArrayList<>();
	private Minecraft client;
	private int stepTicks;
	private BlockPos center;
	private double startY;
	private volatile boolean checksDone;
	private Pig pig;
	private double dragFrom;
	private long dragTick;

	private record Step(String name, BooleanSupplier done) {
	}

	public void onInitializeClient() {
		if (!Boolean.getBoolean("weaponry.ropeDartE2E")) {
			return;
		}
		script();
		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post tickEvent) -> {
			client = Minecraft.getInstance();
			tick();
		});
	}

	private void script() {
		step("open a world", this::openWorld);
		wait("the world to load", () -> client.player != null && client.level != null && client.gui.screen() == null
				&& client.getSingleplayerServer() != null && !client.getSingleplayerServer().getPlayerList().getPlayers().isEmpty());
		climb(0, 0, 11, 0.15);
		climb(3, 0, 23, 0.15);
		climb(3, 3, 23, 0.30);
		drag(0, 0.35);
		drag(3, 0.65);
		run("server checks", () -> withServer(player -> {
			List<String> failed = new ArrayList<>();
			EnchantmentChecks.runAll(player, center.offset(0, 0, 8), failed::add);
			client.execute(() -> {
				checksDone = true;
				failed.forEach(this::fail);
			});
		}));
		wait("the server checks", () -> checksDone);
		run("the long rope", () -> withServer(player -> scene(player, 3, 3, 23)));
		pause(20);
		run("aim along the ground", () -> client.player.setXRot(-3));
		run("a wall 22 blocks away", () -> withServer(player -> {
			for (int x = -3; x <= 3; x++) {
				for (int y = 0; y < 5; y++) {
					player.level().setBlockAndUpdate(center.offset(x, y, 22), Blocks.STONE.defaultBlockState());
				}
			}
		}));
		pause(20);
		throwDart();
		wait("the dart to stick in the wall", () -> dart() != null && dart().isAnchored());
		pause(5);
		run("screenshot", () -> Screenshot.grab(client.gameDirectory, "rope-dart-longline-3.png", client.gameRenderer.mainRenderTarget(), 1, message -> { }));
		pause(5);
	}

	/** Tethers a pig 9 blocks away, holds use, and compares how fast it comes with {@code perTick}. */
	private void drag(int quickReel, double perTick) {
		run("drag " + quickReel, () -> withServer(player -> {
			scene(player, 0, quickReel, 11);
			pig = net.minecraft.world.entity.EntityTypes.PIG.create(player.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			pig.removeAllGoals(goal -> true);
			pig.snapTo(center.getX() + 0.5, center.getY(), center.getZ() + 9.5, 180, 0);
			player.level().addFreshEntity(pig);
		}));
		pause(20);
		run("aim at the pig", () -> {
			client.player.setYRot(0);
			client.player.setXRot(4);
		});
		throwDart();
		wait("the dart to tether the pig", () -> dart() != null && dart().isTethered());
		pause(3);
		run("drag it", () -> hold(client.options.keyUse));
		pause(4);
		run("start measuring", () -> withServer(player -> {
			dragFrom = pig.getZ();
			dragTick = player.level().getGameTime();
		}));
		pause(5);
		run("dragging speed", () -> withServer(player -> {
			double moved = (dragFrom - pig.getZ()) / (player.level().getGameTime() - dragTick);
			Weaponry.LOGGER.info("Quick Reel {} drags: {} blocks per tick", quickReel, moved);
			client.execute(() -> check(Math.abs(moved - perTick) < 0.05, "Quick Reel " + quickReel + " drags " + perTick + " blocks per tick, got " + moved));
			pig.discard();
		}));
		pause(5);
		run("let go", () -> release(client.options.keyUse));
		wait("the dart to come back", () -> dart() == null);
		pause(5);
	}

	/** Throws at a ceiling {@code height} blocks up, then climbs and lowers for a while. */
	private void climb(int longline, int quickReel, int height, double perTick) {
		String name = "Longline " + longline + ", Quick Reel " + quickReel;
		run(name, () -> withServer(player -> scene(player, longline, quickReel, height)));
		pause(20);
		run("look up", () -> client.player.setXRot(-90));
		run(name + ": tooltip", () -> {
			ItemStack stack = client.player.getMainHandItem();
			List<String> lines = stack.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL).stream().map(line -> line.getString()).toList();
			check(lines.stream().anyMatch(line -> line.contains((12 + 4 * longline) + "-block")), "the tooltip has the rope's real length: " + lines);
			check(longline == 0 || lines.contains("Longline III"), "and names the enchantment: " + lines);
		});
		throwDart();
		wait(name + ": the dart to stick in the ceiling", () -> dart() != null && dart().isAnchored());
		pause(5);
		run("climb", () -> hold(client.options.keyJump));
		pause(15);
		run("start measuring", () -> startY = client.player.getY());
		pause(CLIMB_TICKS);
		run(name + ": climbing speed", () -> speed(name + " climbs", perTick, CLIMB_TICKS));
		run("stop climbing", () -> release(client.options.keyJump));
		pause(10);
		run("lower", () -> hold(client.options.keyShift));
		pause(10);
		run("start measuring", () -> startY = client.player.getY());
		pause(LOWER_TICKS);
		run(name + ": lowering speed", () -> speed(name + " lowers", perTick, LOWER_TICKS));
		run("stop lowering", () -> release(client.options.keyShift));
		pause(5);
		run("reel in", () -> hold(client.options.keyUse));
		pause(2);
		run("let go", () -> release(client.options.keyUse));
		wait(name + ": the dart to come back", () -> dart() == null);
		pause(20);
	}

	private void speed(String what, double perTick, int ticks) {
		double moved = Math.abs(client.player.getY() - startY) / ticks;
		Weaponry.LOGGER.info("{}: {} blocks per tick", what, moved);
		check(Math.abs(moved - perTick) < 0.03, what + " " + perTick + " blocks per tick, got " + moved);
	}

	private void throwDart() {
		run("charge", () -> hold(client.options.keyUse));
		// By the server's count, which decides whether it is thrown and can run behind the client's.
		wait("a full charge", () -> serverPlayer().getTicksUsingItem() >= 15);
		run("throw", () -> release(client.options.keyUse));
	}

	private RopeDart dart() {
		return RopeDart.of(client.player);
	}

	/** A floor, a ceiling {@code height} blocks above it, and the rope dart in hand. */
	private void scene(ServerPlayer player, int longline, int quickReel, int height) {
		ServerLevel level = player.level();
		if (center == null) {
			BlockPos spawn = player.blockPosition();
			center = new BlockPos(spawn.getX(), 200, spawn.getZ());
			// Game rules are per world now, so they are set once it is open.
			level.getGameRules().set(GameRules.SPAWN_MOBS, false, level.getServer());
			level.getGameRules().set(GameRules.ADVANCE_TIME, false, level.getServer());
		}
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 24; z++) {
				level.setBlockAndUpdate(center.offset(x, -1, z), Blocks.STONE.defaultBlockState());
			}
			for (int z = -3; z <= 3; z++) {
				for (int y = 5; y <= 30; y++) {
					level.setBlockAndUpdate(center.offset(x, y, z), (y == height ? Blocks.OAK_PLANKS : Blocks.AIR).defaultBlockState());
				}
			}
		}
		player.getInventory().clearContent();
		ItemStack stack = new ItemStack(ModItems.get(WeaponType.ROPE_DART, WeaponMaterial.IRON));
		var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		if (longline > 0) {
			stack.enchant(enchantments.getOrThrow(ModEnchantments.LONGLINE), longline);
		}
		if (quickReel > 0) {
			stack.enchant(enchantments.getOrThrow(ModEnchantments.QUICK_REEL), quickReel);
		}
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		player.inventoryMenu.broadcastChanges();
		player.connection.teleport(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 0, -90);
	}

	// ---- Scenery and runner ----

	private boolean openWorld() {
		if (!(client.gui.screen() instanceof TitleScreen)) {
			return false;
		}
		GameRules rules = new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures());
		rules.set(GameRules.SPAWN_MOBS, false, null);
		rules.set(GameRules.ADVANCE_TIME, false, null);
		LevelSettings settings = new LevelSettings("ropeDartE2E" + System.currentTimeMillis(), GameType.SURVIVAL, new LevelSettings.DifficultySettings(Difficulty.EASY, false, false), true, WorldDataConfiguration.DEFAULT);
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
			Weaponry.LOGGER.error("Rope dart E2E step {} threw", step.name(), e);
			fail(step.name() + " threw " + e);
			steps.poll();
			stepTicks = 0;
		}
	}

	private void finish() {
		if (failures.isEmpty()) {
			Weaponry.LOGGER.info("ROPE DART E2E PASSED");
			client.stop();
		} else {
			failures.forEach(failure -> Weaponry.LOGGER.error("ROPE DART E2E FAILURE: {}", failure));
			Weaponry.LOGGER.error("ROPE DART E2E FAILED: {} checks", failures.size());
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

	private void check(boolean condition, String message) {
		if (!condition && !failures.contains(message)) {
			Weaponry.LOGGER.error("ROPE DART E2E FAILURE: {}", message);
			failures.add(message);
		}
	}

	private void fail(String message) {
		check(false, message);
	}
}
