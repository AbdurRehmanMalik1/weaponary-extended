package net.firstwemine1.weaponry.test;

import java.io.File;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponMaterial;
import net.firstwemine1.weaponry.item.WeaponType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Screenshots of the player holding each two-handed weapon in its pose, to look at while tuning the poses.
 * Only active in {@code ./gradlew runClientPoses}; the pictures land in {@code build/run/clientPoses/screenshots}
 * and the game closes when it's done. Each weapon is shot from the front, three quarters and the side.
 */
public class PoseScreenshots implements ClientModInitializer {
	private static final float YAW = 180;
	private static final float PITCH = -8;
	private static final WeaponType[] WEAPONS = {
			WeaponType.PIKE, WeaponType.HALBERD, WeaponType.GLAIVE, WeaponType.LANCE, WeaponType.GREATSWORD,
			WeaponType.SCIMITAR, WeaponType.WAR_HAMMER, WeaponType.BATTLE_AXE, WeaponType.SCYTHE,
	};

	private final Deque<BooleanSupplier> steps = new ArrayDeque<>();
	private Minecraft client;
	/** Degrees the body is turned away from the camera; the head keeps facing it. */
	private float bodyTurn;

	@Override
	public void onInitializeClient() {
		if (!Boolean.getBoolean("weaponry.poses")) {
			return;
		}
		steps.add(this::openWorld);
		steps.add(() -> client.player != null && client.level != null && client.gui.screen() == null
				&& client.getSingleplayerServer() != null && !client.getSingleplayerServer().getPlayerList().getPlayers().isEmpty());
		// Item stacks can only be made once a world has bound their components.
		run(this::plan);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			client = mc;
			if (mc.player != null) {
				face();
			}
			BooleanSupplier step = steps.peek();
			if (step == null) {
				Weaponry.LOGGER.info("POSE SCREENSHOTS DONE");
				mc.stop();
			} else if (step.getAsBoolean()) {
				steps.poll();
			}
		});
	}

	private void plan() {
		run(this::setScene);
		pause(100);
		run(() -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			if (!client.gui.hud.isHidden()) {
				client.gui.hud.toggle();
			}
		});
		for (WeaponType type : WEAPONS) {
			give(new ItemStack(ModItems.get(type, WeaponMaterial.IRON)));
			pause(10);
			shot(type.id() + "-front", 0);
			shot(type.id() + "-three-quarter", 45);
			shot(type.id() + "-side", 90);
		}
	}

	private void shot(String name, float turn) {
		run(() -> bodyTurn = turn);
		pause(6);
		run(() -> Screenshot.grab(new File("."), name + ".png", client.gameRenderer.mainRenderTarget(), 1, message -> {
		}));
		pause(3);
	}

	// ---- Scenery ----

	private boolean openWorld() {
		if (!(client.gui.screen() instanceof TitleScreen)) {
			return false;
		}
		LevelSettings settings = new LevelSettings("poses" + System.currentTimeMillis(), GameType.CREATIVE,
				new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
		client.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(1, false, false),
				WorldPresets::createNormalWorldDimensions, client.gui.screen());
		return true;
	}

	/** A stone platform high in the sky, at noon, so the player stands out against plain blue. */
	private void setScene() {
		withServerPlayer(player -> {
			BlockPos center = new BlockPos(player.blockPosition().getX(), 220, player.blockPosition().getZ());
			for (int x = -4; x <= 4; x++) {
				for (int z = -4; z <= 4; z++) {
					player.level().setBlockAndUpdate(center.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
				}
			}
			player.level().getServer().getCommands().performPrefixedCommand(
					player.level().getServer().createCommandSourceStack().withSuppressedOutput(), "time set noon");
			player.level().getServer().getCommands().performPrefixedCommand(
					player.level().getServer().createCommandSourceStack().withSuppressedOutput(), "weather clear");
			player.getAbilities().flying = false;
			player.teleportTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
			player.connection.teleport(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, YAW, PITCH);
		});
	}

	/** Look straight at the front camera every tick; the body turns by {@link #bodyTurn}. */
	private void face() {
		var player = client.player;
		player.setYRot(YAW);
		player.setXRot(PITCH);
		player.yRotO = YAW;
		player.xRotO = PITCH;
		player.yHeadRot = YAW;
		player.yHeadRotO = YAW;
		player.yBodyRot = YAW + bodyTurn;
		player.yBodyRotO = YAW + bodyTurn;
	}

	// ---- Steps ----

	private void run(Runnable action) {
		steps.add(() -> {
			action.run();
			return true;
		});
	}

	private void pause(int ticks) {
		int[] left = {ticks};
		steps.add(() -> --left[0] <= 0);
	}

	private void give(ItemStack stack) {
		run(() -> withServerPlayer(player -> {
			player.getInventory().clearContent();
			player.getInventory().setSelectedSlot(0);
			player.getInventory().setItem(0, stack.copy());
			player.getInventory().setItem(Inventory.SLOT_OFFHAND, ItemStack.EMPTY);
			player.inventoryMenu.broadcastChanges();
		}));
	}

	private ServerPlayer serverPlayer() {
		return client.getSingleplayerServer().getPlayerList().getPlayers().get(0);
	}

	private void withServerPlayer(Consumer<ServerPlayer> action) {
		client.getSingleplayerServer().execute(() -> action.accept(serverPlayer()));
	}
}
