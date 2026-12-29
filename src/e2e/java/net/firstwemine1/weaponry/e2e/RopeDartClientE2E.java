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
import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

/**
 * The rope dart's Longline and Quick Reel in a real client, where the thrower's own movement on the rope runs: throws
 * it with the keys, climbs, lowers, drags a pig and reels in, and checks the speeds. Also runs {@link EnchantmentChecks}.
 * Only active in {@code ./gradlew runClientRopeDart}; exits with status 1 if a check fails.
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
	private PigEntity pig;
	private double dragFrom;
	private long dragTick;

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
		if (!Boolean.getBoolean("weaponry.ropeDartE2E")) {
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
		run("aim along the ground", () -> client.player.xRot = -3);
		run("a wall 22 blocks away", () -> withServer(player -> {
			for (int x = -3; x <= 3; x++) {
				for (int y = 0; y < 5; y++) {
					((ServerWorld) player.level).setBlockAndUpdate(center.offset(x, y, 22), Blocks.STONE.defaultBlockState());
				}
			}
		}));
		pause(20);
		throwDart();
		wait("the dart to stick in the wall", () -> dart() != null && dart().isAnchored());
		pause(5);
		run("screenshot", () -> screenshot("rope-dart-longline-3"));
		pause(5);
	}

	/** Tethers a pig 9 blocks away, holds use, and compares how fast it comes with {@code perTick}. */
	private void drag(int quickReel, double perTick) {
		run("drag " + quickReel, () -> withServer(player -> {
			scene(player, 0, quickReel, 11);
			pig = EntityType.PIG.create((ServerWorld) player.level);
			pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			pig.moveTo(center.getX() + 0.5, center.getY(), center.getZ() + 9.5, 180, 0);
			player.level.addFreshEntity(pig);
		}));
		pause(20);
		run("aim at the pig", () -> {
			client.player.yRot = 0;
			client.player.xRot = 4;
		});
		throwDart();
		wait("the dart to tether the pig", () -> dart() != null && dart().isTethered());
		pause(3);
		run("drag it", () -> hold(client.options.keyUse));
		pause(4);
		run("start measuring", () -> withServer(player -> {
			dragFrom = pig.getZ();
			dragTick = player.level.getGameTime();
		}));
		pause(5);
		run("dragging speed", () -> withServer(player -> {
			double moved = (dragFrom - pig.getZ()) / (player.level.getGameTime() - dragTick);
			Weaponry.LOGGER.info("Quick Reel {} drags: {} blocks per tick", quickReel, moved);
			client.execute(() -> check(Math.abs(moved - perTick) < 0.05, "Quick Reel " + quickReel + " drags " + perTick + " blocks per tick, got " + moved));
			pig.remove();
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
		run("look up", () -> client.player.xRot = -90);
		run(name + ": tooltip", () -> {
			ItemStack stack = client.player.getMainHandItem();
			List<String> lines = new ArrayList<>();
			stack.getTooltipLines(client.player, ITooltipFlag.TooltipFlags.NORMAL).forEach(line -> lines.add(line.getString()));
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
	private void scene(ServerPlayerEntity player, int longline, int quickReel, int height) {
		ServerWorld level = (ServerWorld) player.level;
		if (center == null) {
			BlockPos spawn = level.getSharedSpawnPos();
			center = new BlockPos(spawn.getX(), 200, spawn.getZ());
			level.setDayTime(6000);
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
		player.inventory.clearContent();
		ItemStack stack = new ItemStack(ModItems.get(WeaponType.ROPE_DART, WeaponMaterial.IRON));
		if (longline > 0) {
			stack.enchant(ModEnchantments.LONGLINE, longline);
		}
		if (quickReel > 0) {
			stack.enchant(ModEnchantments.QUICK_REEL, quickReel);
		}
		player.setItemInHand(Hand.MAIN_HAND, stack);
		player.inventoryMenu.broadcastChanges();
		player.connection.teleport(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 0, -90);
	}

	// ---- Scenery and runner ----

	private boolean openWorld() {
		if (!(client.screen instanceof MainMenuScreen) || client.getOverlay() != null) {
			return false;
		}
		GameRules rules = new GameRules();
		rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
		rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
		WorldSettings settings = new WorldSettings("ropeDartE2E" + System.currentTimeMillis(), GameType.SURVIVAL, false, Difficulty.EASY, true, rules, net.minecraft.util.datafix.codec.DatapackCodec.DEFAULT);
		net.minecraft.util.registry.DynamicRegistries.Impl registries = net.minecraft.util.registry.DynamicRegistries.builtin();
		client.createLevel(settings.levelName(), settings, registries, net.minecraft.world.gen.settings.DimensionGeneratorSettings.makeDefault(
				registries.registryOrThrow(net.minecraft.util.registry.Registry.DIMENSION_TYPE_REGISTRY),
				registries.registryOrThrow(net.minecraft.util.registry.Registry.BIOME_REGISTRY),
				registries.registryOrThrow(net.minecraft.util.registry.Registry.NOISE_GENERATOR_SETTINGS_REGISTRY)).withSeed(false, java.util.OptionalLong.of(1)));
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
			Weaponry.LOGGER.error("ROPE DART E2E FAILURE: {}", message);
			failures.add(message);
		}
	}

	private void fail(String message) {
		check(false, message);
	}
}
