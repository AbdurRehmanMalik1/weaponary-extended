package net.firstwemine1.weaponry.e2e;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponMaterial;
import net.firstwemine1.weaponry.item.WeaponType;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.client.settings.PointOfView;
import net.minecraft.util.ScreenShotHelper;

/**
 * Scripted check of the lance's Heavy Shaft, the pike's brace lock and the gauntlets' Combo in a real
 * client with its integrated server, one step per client tick. {@code E2EHook} feeds it client ticks,
 * only in {@code ./gradlew runClientE2E} (which opens a game window); it exits with status 1 if any
 * check fails.
 *
 * <p>Client side: the real movement and jump keys against the brace, the attack speed and cooldown the
 * client sees, and the tooltips. Server side (through the integrated server): the combo's damage.
 * The same file serves every loader and version; {@link Versioned} holds what differs.
 */
public class MeleeClientE2E {
	private static final int STEP_TIMEOUT = 600;
	private static final double EPSILON = 1.0e-4;

	private final Deque<Step> steps = new ArrayDeque<>();
	private final List<String> failures = new ArrayList<>();
	private Minecraft client;
	private int stepTicks;
	private BlockPos home;

	private static final class Step {
		final String name;
		final BooleanSupplier done;

		Step(String name, BooleanSupplier done) {
			this.name = name;
			this.done = done;
		}
	}

	public MeleeClientE2E() {
		script();
	}

	/** Once per client tick, at the end of the tick. */
	public void tick(Minecraft mc) {
		client = mc;
		Step step = steps.peek();
		if (step == null) {
			finish();
			return;
		}
		stepTicks++;
		try {
			if (step.done.getAsBoolean()) {
				steps.poll();
				stepTicks = 0;
			} else if (stepTicks > STEP_TIMEOUT) {
				fail("timed out: " + step.name);
				steps.poll();
				stepTicks = 0;
			}
		} catch (RuntimeException e) {
			e.printStackTrace();
			fail(step.name + " threw " + e);
			steps.poll();
			stepTicks = 0;
		}
	}

	private void finish() {
		if (failures.isEmpty()) {
			log("CLIENT E2E PASSED");
			client.stop();
		} else {
			for (String failure : failures) {
				log("CLIENT E2E FAILURE: " + failure);
			}
			log("CLIENT E2E FAILED: " + failures.size() + " checks");
			Runtime.getRuntime().halt(1);
		}
	}

	private static void log(String message) {
		System.out.println("[weaponry] " + message);
		System.out.flush();
	}

	private void script() {
		step("open a world", () -> Versioned.openWorld(client));
		wait("the world to load", () -> client.player != null && client.level != null && Versioned.noScreen(client)
				&& client.getSingleplayerServer() != null && !client.getSingleplayerServer().getPlayerList().getPlayers().isEmpty());
		run("build the test range", this::buildRange);
		// The new materials first: every netherite (and copper) weapon is registered and wired up.
		run("new materials", () -> {
			for (String failure : NewMaterialsCheck.run()) {
				fail(failure);
			}
			check(NewMaterialsCheck.checked > 0, "no new-material weapons were checked");
			System.out.println("[weaponry] new materials: " + NewMaterialsCheck.checked + " weapons checked");
		});
		// ./gradlew runClientE2E -Pe2eSuite=materials runs only that.
		if ("materials".equals(System.getProperty("weaponry.e2eSuite"))) {
			return;
		}
		pause(20);
		pike();
		lance();
		gauntlets();
		twoHandedPoses();
	}

	// ---- Pike: brace lock ----

	private void pike() {
		final Vector3d[] start = new Vector3d[1];
		give(() -> weapon(WeaponType.PIKE, WeaponMaterial.IRON));
		recenter();
		pause(10);
		run("pike tooltip", () -> check(tooltip().contains("Brace (sneak still): plants the pike"), "pike tooltip names the brace lock:\n" + tooltip()));
		// The controls: if the keys don't move the player, "didn't move" below proves nothing. They wait (up
		// to the step timeout) rather than use a fixed window: right after a teleport the client can take a
		// moment to accept input. A timeout is a failed control.
		run("control: walk left", () -> {
			start[0] = client.player.position();
			hold(client.options.keyLeft);
		});
		wait("control: holding left moves the player", () -> horizontal(client.player.position(), start[0]) > 0.3);
		run("let go of left", () -> release(client.options.keyLeft));
		recenter();
		pause(10);
		run("control: jump", () -> {
			start[0] = client.player.position();
			hold(client.options.keyJump);
		});
		wait("control: holding jump lifts the player", () -> client.player.position().y - start[0].y > 0.3);
		run("let go of jump", () -> release(client.options.keyJump));
		pause(20);
		run("sneak", () -> hold(client.options.keyShift));
		pause(15);
		run("braced", () -> {
			check(client.player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "client movement speed 0 while braced, was "
					+ client.player.getAttributeValue(Attributes.MOVEMENT_SPEED));
			start[0] = client.player.position();
			hold(client.options.keyLeft);
			hold(client.options.keyJump);
		});
		pause(20);
		run("braced player didn't move or jump", () -> {
			release(client.options.keyLeft);
			release(client.options.keyJump);
			Vector3d now = client.player.position();
			check(horizontal(now, start[0]) < 0.05, "braced player moved " + horizontal(now, start[0]) + " blocks");
			check(now.y - start[0].y < 0.05, "braced player jumped " + (now.y - start[0].y) + " blocks");
		});
		run("stand up", () -> release(client.options.keyShift));
		pause(5);
		run("walk after bracing", () -> {
			check(client.player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0, "movement speed back after standing up");
			start[0] = client.player.position();
			hold(client.options.keyLeft);
		});
		wait("the player walks again after the brace", () -> horizontal(client.player.position(), start[0]) > 0.3);
		run("let go of left", () -> release(client.options.keyLeft));
		recenter();
		pause(10);
		run("jump after bracing", () -> {
			start[0] = client.player.position();
			hold(client.options.keyJump);
		});
		wait("the player jumps again after the brace", () -> client.player.position().y - start[0].y > 0.3);
		run("let go of jump", () -> release(client.options.keyJump));
		pause(20);
		// Switching items unbraces too.
		run("sneak again", () -> hold(client.options.keyShift));
		pause(15);
		run("braced again", () -> check(client.player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "braced a second time"));
		give(() -> new ItemStack(Items.IRON_SWORD));
		pause(5);
		run("switching items unbraces", () -> {
			check(client.player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0, "still rooted after switching to a sword");
			release(client.options.keyShift);
		});
		pause(5);
	}

	// ---- Lance: Heavy Shaft ----

	private void lance() {
		give(() -> weapon(WeaponType.LANCE, WeaponMaterial.IRON));
		recenter();
		pause(10);
		run("lance tooltip", () -> check(tooltip().contains("Heavy Shaft: slower attacks on foot"), "lance tooltip names Heavy Shaft:\n" + tooltip()));
		run("lance on foot", () -> {
			double speed = client.player.getAttributeValue(Attributes.ATTACK_SPEED);
			check(Math.abs(speed - 0.6) < EPSILON, "lance attack speed on foot 0.6, was " + speed);
			check(Math.abs(client.player.getCurrentItemAttackStrengthDelay() - 20 / 0.6f) < 0.01f,
					"attack cooldown 1.67 s on foot, was " + client.player.getCurrentItemAttackStrengthDelay() / 20 + " s");
		});
		run("mount a horse", () -> withServerPlayer(player -> {
			Entity horse = Versioned.spawnHorse(Versioned.level(player), player.getX(), player.getY(), player.getZ());
			Versioned.ride(player, horse);
		}));
		pause(10);
		run("lance mounted", () -> {
			check(client.player.isPassenger(), "control: the client sees the player riding");
			double speed = client.player.getAttributeValue(Attributes.ATTACK_SPEED);
			check(Math.abs(speed - 0.8) < EPSILON, "lance attack speed mounted 0.8, was " + speed);
		});
		run("dismount", () -> withServerPlayer(player -> {
			Entity horse = player.getVehicle();
			player.stopRiding();
			if (horse != null) {
				Versioned.remove(horse);
			}
		}));
		recenter();
		pause(10);
		run("lance on foot again", () -> check(Math.abs(client.player.getAttributeValue(Attributes.ATTACK_SPEED) - 0.6) < EPSILON,
				"lance attack speed back to 0.6 after dismounting"));
		give(() -> new ItemStack(Items.IRON_SWORD));
		pause(5);
		run("no lance penalty on a sword", () -> check(Math.abs(client.player.getAttributeValue(Attributes.ATTACK_SPEED) - 1.6) < EPSILON,
				"sword attack speed 1.6, was " + client.player.getAttributeValue(Attributes.ATTACK_SPEED)));
	}

	// ---- Gauntlets: Combo (server-side damage on the integrated server) ----

	private void gauntlets() {
		give(() -> weapon(WeaponType.GAUNTLETS, WeaponMaterial.IRON));
		recenter();
		pause(10);
		run("gauntlets tooltip", () -> check(tooltip().contains("Combo: each full-charge hit"), "gauntlets tooltip names Combo:\n" + tooltip()));
		// Iron gauntlets hit for 3; then +0.5 per stack up to +2, 5 ticks apart (inside the 1 s window).
		hitSeries("iron combo builds and caps", 3, new float[] { 0, 0.5f, 1.0f, 1.5f, 2.0f, 2.0f }, 1.0f);
		pause(25);
		hitSeries("iron combo expired after 1 s", 3, new float[] { 0 }, 1.0f);
		pause(25);
		hitSeries("before a weak hit", 3, new float[] { 0, 0.5f }, 1.0f);
		hitSeries("weak hit", -1, new float[] { 0 }, 0.2f);
		hitSeries("weak hit reset the combo", 3, new float[] { 0 }, 1.0f);
		pause(25);
		give(() -> weapon(WeaponType.GAUNTLETS, WeaponMaterial.GOLDEN));
		pause(10);
		// Golden gauntlets hit for 1; ability numbers ×1.5, so +0.75 per stack.
		hitSeries("golden combo is stronger", 1, new float[] { 0, 0.75f, 1.5f }, 1.0f);
		give(() -> ItemStack.EMPTY);
		pause(3);
	}

	/**
	 * Full- or part-charge hits on fresh cows, 5 ticks apart. Each hit's damage must be {@code base}
	 * plus {@code bonus[i]} ({@code base} -1: don't check the damage).
	 */
	private void hitSeries(String name, float base, float[] bonus, float charge) {
		final List<Float> dealt = Collections.synchronizedList(new ArrayList<Float>());
		for (int i = 0; i < bonus.length; i++) {
			final int index = i;
			run(name + " hit " + i, () -> withServerPlayer(player -> {
				LivingEntity cow = Versioned.spawnCow(Versioned.level(player), home.getX() - 2.5 + index, home.getY(), home.getZ() - 1.5);
				setCharge(player, charge);
				player.attack(cow);
				dealt.add(100 - cow.getHealth());
				Versioned.remove(cow);
			}));
			pause(5);
		}
		run(name, () -> {
			check(dealt.size() == bonus.length, name + ": " + dealt.size() + " of " + bonus.length + " hits ran");
			for (int i = 0; i < dealt.size() && base >= 0; i++) {
				check(Math.abs(dealt.get(i) - (base + bonus[i])) < EPSILON,
						name + ": hit " + i + " dealt " + dealt.get(i) + ", expected " + (base + bonus[i]) + " (all: " + dealt + ")");
			}
		});
	}

	/** Sets how far the attack has charged (0-1) by moving the player's attack-strength ticker. */
	private static void setCharge(ServerPlayerEntity player, float charge) {
		float delay = player.getCurrentItemAttackStrengthDelay();
		try {
			Field ticker = LivingEntity.class.getDeclaredField("attackStrengthTicker");
			ticker.setAccessible(true);
			ticker.setInt(player, Math.max(0, (int) Math.ceil(charge * delay - 0.5f)));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	// ---- Steps ----

	// ---- Two-handed holding poses: a third-person screenshot of one weapon from each group ----

	private void twoHandedPoses() {
		run("third person for the two-handed poses", () -> client.options.setCameraType(PointOfView.THIRD_PERSON_FRONT));
		for (WeaponType type : new WeaponType[] {WeaponType.PIKE, WeaponType.HALBERD, WeaponType.GREATSWORD, WeaponType.WAR_HAMMER}) {
			give(() -> weapon(type, WeaponMaterial.IRON));
			pause(15);
			run("two-handed pose " + type.id(), () -> ScreenShotHelper.grab(client.gameDirectory, "pose-" + type.id() + ".png",
					client.getWindow().getWidth(), client.getWindow().getHeight(), client.getMainRenderTarget(), message -> {
					}));
		}
		run("back to first person", () -> client.options.setCameraType(PointOfView.FIRST_PERSON));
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
		final int[] left = { ticks };
		step("wait " + ticks + " ticks", () -> --left[0] <= 0);
	}

	/** Item stacks are made when the step runs: on some versions they can't exist before the game has loaded. */
	private void give(Supplier<ItemStack> stack) {
		run("give an item", () -> withServerPlayer(player -> Versioned.give(player, stack.get())));
	}

	private static ItemStack weapon(WeaponType type, WeaponMaterial material) {
		return new ItemStack(ModItems.get(type, material));
	}

	// ---- Scenery ----

	/** A stone floor high above the terrain, so nothing gets in the way of walking. */
	private void buildRange() {
		ServerPlayerEntity player = serverPlayer();
		BlockPos at = player.blockPosition();
		home = new BlockPos(at.getX(), 200, at.getZ());
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				Versioned.level(player).setBlockAndUpdate(home.offset(x, -1, z), Blocks.STONE.defaultBlockState());
			}
		}
		player.connection.teleport(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
	}

	private void recenter() {
		run("back to the middle of the range", () -> withServerPlayer(player ->
				player.connection.teleport(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0)));
	}

	private ServerPlayerEntity serverPlayer() {
		return client.getSingleplayerServer().getPlayerList().getPlayers().get(0);
	}

	private void withServerPlayer(Consumer<ServerPlayerEntity> action) {
		client.getSingleplayerServer().execute(() -> action.accept(serverPlayer()));
	}

	// ---- Input and reading the client's state ----

	private void hold(KeyBinding key) {
		KeyBinding.set(key.getDefaultKey(), true);
	}

	private void release(KeyBinding key) {
		KeyBinding.set(key.getDefaultKey(), false);
	}

	private String tooltip() {
		StringBuilder text = new StringBuilder();
		for (ITextComponent line : Versioned.tooltip(client, client.player.getMainHandItem())) {
			text.append(line.getString()).append('\n');
		}
		return text.toString();
	}

	private static double horizontal(Vector3d a, Vector3d b) {
		double dx = a.x - b.x;
		double dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	private void check(boolean condition, String message) {
		if (!condition) {
			fail(message);
		}
	}

	private void fail(String message) {
		if (!failures.contains(message)) {
			log("CLIENT E2E FAILURE: " + message);
			failures.add(message);
		}
	}
}
