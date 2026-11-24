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
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.sounds.SoundSource;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;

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

	private record Step(String name, BooleanSupplier done) {
	}

	public void onInitializeClient() {
		if (!Boolean.getBoolean("weaponry.parasolE2E")) {
			return;
		}
		script();
		NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterLevel context) -> {
			if (watching && client != null && client.player != null) {
				ItemStack held = client.player.getMainHandItem();
				float open = new net.firstwemine1.weaponry.client.parasol.ParasolOpen().get(held, client.level, client.player, 0,
						net.minecraft.world.item.ItemDisplayContext.NONE) ? 1.0f : 0.0f;
				frames++;
				if (open != 1.0f || !Parasol.openIn(client.player, held)) {
					closedFrames++;
				}
			}
		});
		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post tickEvent) -> {
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			client = mc;
			tick();
		});
	}

	private void script() {
		step("open a world", this::openWorld);
		wait("the world to load", () -> client.player != null && client.level != null && client.gui.screen() == null
				&& client.getSingleplayerServer() != null && !client.getSingleplayerServer().getPlayerList().getPlayers().isEmpty());
		run("build the range", this::buildRange);
		// Test runs keep the game silent; the sound engine may skip silent sounds, so turn it up a little.
		run("listen to sounds", () -> {
			client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.05);
			client.getSoundManager().addListener((SoundEventListener) (sound, events, range) -> {
				heard.add(sound.getIdentifier().toString());
				if (sound.getIdentifier().getPath().startsWith("weather.rain") && Parasol.open(client.player)) {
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
		run("first person", () -> client.options.setCameraType(CameraType.FIRST_PERSON));
		run("open for the camera check", () -> {
			heard.clear();
			hold(client.options.keyUse);
		});
		pause(10);
		run("opening sound", () -> check(heard.contains("weaponry:item.parasol.open"), "opening the parasol plays its sound, heard " + heard));
		run("camera moved behind", () -> check(client.options.getCameraType() == CameraType.THIRD_PERSON_BACK,
				"opening the canopy switches to third person, camera " + client.options.getCameraType()));
		run("close", () -> release(client.options.keyUse));
		pause(10);
		run("camera back", () -> check(client.options.getCameraType() == CameraType.FIRST_PERSON,
				"closing it switches back to first person, camera " + client.options.getCameraType()));
		run("turn the setting off", () -> Weaponry.config().parasolThirdPerson = false);
		run("open with the setting off", () -> hold(client.options.keyUse));
		pause(10);
		run("camera stays", () -> check(Parasol.canopy(client.player) && client.options.getCameraType() == CameraType.FIRST_PERSON,
				"with parasolThirdPerson off the camera stays in first person, camera " + client.options.getCameraType()));
		run("close again", () -> release(client.options.keyUse));
		pause(10);
		run("turn the setting back on", () -> Weaponry.config().parasolThirdPerson = true);
		run("third person kept: start in third person", () -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		run("open in third person", () -> hold(client.options.keyUse));
		pause(10);
		run("close from third person", () -> release(client.options.keyUse));
		pause(10);
		run("a camera the player chose stays", () -> check(client.options.getCameraType() == CameraType.THIRD_PERSON_FRONT,
				"opening and closing in third person leaves the camera alone, camera " + client.options.getCameraType()));
		run("first person again", () -> client.options.setCameraType(CameraType.FIRST_PERSON));

		// ---- Rain on the parasol ----
		run("start rain", () -> withServer(player -> player.level().getServer().setWeatherParameters(0, 6000, true, false)));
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
		run("clear the weather", () -> withServer(player -> player.level().getServer().setWeatherParameters(6000, 0, false, false)));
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
			check(client.player.getInventory().getSelectedSlot() == 0, "scrolling didn't change the hotbar slot");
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
		arrow("from the front and above", new Vec3(0, 3.0, 6), new Vec3(0, 0.9, 0), false);
		arrow("level from the front", new Vec3(0, 0.95, 5), new Vec3(0, 0.95, 0), false);
		arrow("control: level from behind", new Vec3(0, 0.8, -5), new Vec3(0, 0.8, 0), true);

		// ---- Folded by a melee hit ----
		run("a villager swings at the player", () -> withServer(player -> {
			Villager villager = EntityTypes.VILLAGER.create(player.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			villager.snapTo(player.getX() + 1, player.getY(), player.getZ());
			player.level().addFreshEntity(villager);
			player.hurtServer(player.level(), player.damageSources().mobAttack(villager), 1.0f);
			villager.discard();
		}));
		pause(5);
		run("folded", () -> {
			check(!Parasol.open(serverPlayer()), "server: a melee hit snaps the parasol shut");
			check(!Parasol.open(client.player), "client: the parasol is shut");
			check(client.player.getCooldowns().isOnCooldown(Parasol.ITEM.getDefaultInstance()), "the parasol is on cooldown after folding");
			check(near(client.player.getBbHeight(), 1.8f), "hitbox back to standing, was " + client.player.getBbHeight());
		});
		run("let go of use", () -> release(client.options.keyUse));
		pause(40);

		// ---- Drift ----
		run("control: a 12 block fall without the parasol", () -> withServer(player -> {
			player.setHealth(player.getMaxHealth());
			player.teleportTo(player.getX(), player.getY() + 12, player.getZ());
		}));
		wait("land", () -> client.player.onGround() && client.player.getDeltaMovement().y > -0.1);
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
		run("third person for drift", () -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		pause(5);
		run("screenshot drift", () -> screenshot("parasol-drift"));
		wait("land under the parasol", () -> client.player.onGround());
		pause(10);
		run("no fall damage", () -> check(serverPlayer().getHealth() == serverPlayer().getMaxHealth(), "landing under the parasol does no damage, health "
				+ serverPlayer().getHealth()));
		run("let go", () -> release(client.options.keyUse));
		run("first person", () -> client.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/** Third-person screenshots from the front, the back and the side. */
	private void shots(String name) {
		run("hide the HUD", () -> hideHud(true));
		run("front camera", () -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		pause(8);
		run("screenshot front", () -> screenshot("parasol-" + name + "-front"));
		run("back camera", () -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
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
			client.options.setCameraType(CameraType.FIRST_PERSON);
			hideHud(false);
		});
		pause(4);
	}

	/**
	 * Side view: the camera looks west from behind (so from the east), while the body and head keep facing south.
	 * Off: looking south again.
	 */
	private void sideView(boolean on) {
		LocalPlayer player = client.player;
		if (on) {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
		float view = on ? 90 : 0;
		player.setYRot(view);
		player.yRotO = view;
		player.setXRot(on ? 12 : 0);
		player.xRotO = player.getXRot();
		player.yBodyRot = 0;
		player.yBodyRotO = 0;
		player.yHeadRot = 0;
		player.yHeadRotO = 0;
	}

	/** Fires an arrow straight down onto the canopy, through its centre toward the player, using the server's geometry. */
	private void atCanopy(String name) {
		Vec3[] aim = new Vec3[2];
		run("find the canopy " + name, () -> withServer(player -> {
			Vec3[] disc = Parasol.disc(player);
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
	private void arrow(String name, Vec3 from, Vec3 to, boolean shouldHit) {
		run("shoot " + name, () -> arrowNow(from, to));
		arrowResult(name, shouldHit);
	}

	private final int[] durability = new int[1];

	private void arrowNow(Vec3 from, Vec3 to) {
		withServer(player -> {
			player.setHealth(player.getMaxHealth());
			durability[0] = Parasol.openStack(player).getDamageValue();
			Vec3 feet = player.position();
			Vec3 start = feet.add(from);
			Vec3 dir = feet.add(to).subtract(start);
			Arrow arrow = new Arrow(player.level(), start.x, start.y, start.z, new ItemStack(Items.ARROW), null);
			arrow.shoot(dir.x, dir.y, dir.z, 3.0f, 0);
			player.level().addFreshEntity(arrow);
		});
	}

	private void arrowResult(String name, boolean shouldHit) {
		pause(25);
		run("result: " + name, () -> {
			ServerPlayer player = serverPlayer();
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

	private boolean openWorld() {
		if (!(client.gui.screen() instanceof TitleScreen)) {
			return false;
		}
		GameRules rules = new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures());
		rules.set(GameRules.SPAWN_MOBS, false, null);
		rules.set(GameRules.ADVANCE_TIME, false, null);
		LevelSettings settings = new LevelSettings("parasolE2E" + System.currentTimeMillis(), GameType.SURVIVAL, new LevelSettings.DifficultySettings(Difficulty.EASY, false, false), true, WorldDataConfiguration.DEFAULT);
		client.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(1, false, false),
				WorldPresets::createNormalWorldDimensions, client.gui.screen());
		return true;
	}

	/** A stone floor high above the terrain, with the player facing south. */
	private void buildRange() {
		ServerPlayer player = serverPlayer();
		ServerLevel level = player.level();
		// Game rules are per world now, so they are set once it is open.
		level.getGameRules().set(GameRules.SPAWN_MOBS, false, level.getServer());
		level.getGameRules().set(GameRules.ADVANCE_TIME, false, level.getServer());
		level.dimensionTypeRegistration().value().defaultClock()
				.ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, 6000));
		BlockPos spawn = player.blockPosition();
		BlockPos center = new BlockPos(spawn.getX(), 200, spawn.getZ());
		for (int x = -8; x <= 8; x++) {
			for (int z = -8; z <= 8; z++) {
				level.setBlockAndUpdate(center.offset(x, -1, z), Blocks.STONE.defaultBlockState());
			}
		}
		// Plains over the range, so it rains here: up at this height a cool spawn biome would snow.
		level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput(),
				"fillbiome %d %d %d %d %d %d minecraft:plains".formatted(center.getX() - 8, center.getY() - 1, center.getZ() - 8,
						center.getX() + 8, center.getY() + 8, center.getZ() + 8));
		player.teleportTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
		player.connection.teleport(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 0, 0);
	}

	private void give() {
		run("give the parasol", () -> withServer(player -> {
			player.getInventory().clearContent();
			player.getInventory().setSelectedSlot(0);
			player.getInventory().setItem(0, new ItemStack(Parasol.ITEM));
			player.getInventory().setItem(1, new ItemStack(Items.TORCH));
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

	private void hold(KeyMapping key) {
		KeyMapping.set(key.getDefaultKey(), true);
	}

	private void release(KeyMapping key) {
		KeyMapping.set(key.getDefaultKey(), false);
	}

	/** One notch of the real mouse wheel, through MouseHandler.onScroll like a real scroll. */
	private void scroll(double notches) {
		try {
			Method onScroll = MouseHandler.class.getDeclaredMethod("onScroll", long.class, double.class, double.class);
			onScroll.setAccessible(true);
			onScroll.invoke(client.mouseHandler, client.getWindow().handle(), 0.0, notches);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private int tilt() {
		return serverPlayer().getMainHandItem().getOrDefault(ModComponents.PARASOL_TILT, -1);
	}

	private String tooltip() {
		ItemStack stack = client.player.getMainHandItem();
		StringBuilder text = new StringBuilder();
		for (Component line : stack.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL)) {
			text.append(line.getString()).append('\n');
		}
		return text.toString();
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.02f;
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
			Weaponry.LOGGER.error("PARASOL E2E FAILURE: {}", message);
			failures.add(message);
		}
	}

	private void fail(String message) {
		check(false, message);
	}

	/** The HUD is a toggle now, so this flips it only when it isn't already the wanted way. */
	private void hideHud(boolean hidden) {
		if (client.gui.hud.isHidden() != hidden) {
			client.gui.hud.toggle();
		}
	}
}
