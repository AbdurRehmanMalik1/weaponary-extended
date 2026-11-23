package net.firstwemine1.weaponry.test;

import java.lang.reflect.Field;
import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.blowgun.Blowgun;
import net.firstwemine1.weaponry.blowgun.BlowgunItem;
import net.firstwemine1.weaponry.blowgun.Dart;
import net.firstwemine1.weaponry.blowgun.DartType;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The blowgun and its darts: the breath, ammo, durability, damage, each dart's effect, Hush and the recipes. */
public class BlowgunGameTest implements FabricGameTest {
	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new GameTestAssertException(message);
		}
	}

	private static void floor(GameTestHelper helper, int sizeX, int sizeZ) {
		for (int x = 0; x < sizeX; x++) {
			for (int z = 0; z < sizeZ; z++) {
				helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
	}

	/** A survival player at the test's (1, 1, 1), facing world south (+Z), level. */
	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1)));
		player.moveTo(at.x, at.y, at.z, 0, 0);
		TestPlayers.noSpawnProtection(player);
		return player;
	}

	/** This player's darts (tests run side by side, so others' darts may be near). */
	private static List<Dart> darts(GameTestHelper helper, ServerPlayer player) {
		return helper.getLevel().getEntitiesOfClass(Dart.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(40),
				dart -> dart.getOwner() == player);
	}

	/** Blows with the blowgun held for {@code ticks}, the way letting go of use does. */
	private static void blow(ServerPlayer player, int ticks) {
		ItemStack blowgun = player.getMainHandItem();
		blowgun.releaseUsing(player.level(), player, blowgun.getUseDuration(player) - ticks);
	}

	// ---- The breath ----

	/** Puff: a 0.4 s breath shoots one dart from the off hand, out of the tube's end, at speed 2; costs 1 durability. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void puffShootsADart(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blowgun.ITEM));
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Blowgun.dart(DartType.VENOM), 5));
		blow(player, BlowgunItem.DRAW_TICKS);
		List<Dart> darts = darts(helper, player);
		check(darts.size() == 1, "one dart, found " + darts.size());
		Dart dart = darts.get(0);
		check(dart.dartType() == DartType.VENOM, "the off-hand dart was used: " + dart.dartType());
		check(Math.abs(dart.getDeltaMovement().length() - BlowgunItem.SPEED) < 0.1, "speed 2.0, was " + dart.getDeltaMovement().length());
		Vec3 muzzle = BlowgunItem.muzzle(player);
		check(dart.position().distanceTo(muzzle) < 0.01, "it leaves from the tube's end in front of the mouth, " + dart.position() + " vs " + muzzle);
		check(dart.getDeltaMovement().z > 1.5, "straight ahead (south)");
		check(player.getOffhandItem().getCount() == 4, "one dart used");
		check(player.getMainHandItem().getDamageValue() == 1, "1 durability per shot");
		helper.succeed();
	}

	/** A breath shorter than 0.4 s doesn't shoot. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void tooShortABreathDoesNothing(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blowgun.ITEM));
		player.getInventory().add(new ItemStack(Blowgun.dart(DartType.BAMBOO), 5));
		blow(player, BlowgunItem.DRAW_TICKS - 1);
		check(darts(helper, player).isEmpty(), "no dart");
		check(player.getInventory().countItem(Blowgun.dart(DartType.BAMBOO)) == 5, "no dart used");
		helper.succeed();
	}

	/** Long Breath: holding 1.2 s blows it at 2.6, from the inventory when the hands have none. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void longBreathIsFaster(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blowgun.ITEM));
		player.getInventory().add(new ItemStack(Blowgun.dart(DartType.BAMBOO), 5));
		blow(player, BlowgunItem.LONG_BREATH_TICKS + 10);
		Dart dart = darts(helper, player).get(0);
		check(Math.abs(dart.getDeltaMovement().length() - BlowgunItem.LONG_BREATH_SPEED) < 0.1, "speed 2.6, was " + dart.getDeltaMovement().length());
		check(player.getInventory().countItem(Blowgun.dart(DartType.BAMBOO)) == 4, "a dart from the inventory was used");
		helper.succeed();
	}

	/** No darts, no shot (survival); raising it fails too. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void noDartsNoShot(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blowgun.ITEM));
		check(!player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction(),
				"it can't be raised without darts");
		blow(player, BlowgunItem.LONG_BREATH_TICKS);
		check(darts(helper, player).isEmpty(), "no dart without ammo");
		helper.succeed();
	}

	// ---- Hits ----

	/** Fires a dart of {@code type} from the player at a pig 4 blocks ahead; {@code then} runs once it's hit. */
	private static void shootPig(GameTestHelper helper, DartType type, java.util.function.Consumer<Pig> then) {
		floor(helper, 3, 8);
		ServerPlayer player = player(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 5));
		pig.moveTo(player.getX(), player.getY(), player.getZ() + 4, 0, 0);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blowgun.ITEM));
		player.getInventory().add(new ItemStack(Blowgun.dart(type), 1));
		player.setXRot(10);   // a little down, at the pig's middle
		blow(player, BlowgunItem.DRAW_TICKS);
		helper.succeedWhen(() -> {
			check(pig.getHealth() < pig.getMaxHealth(), "the dart hit the pig");
			then.accept(pig);
		});
	}

	/** 2 damage, no crit, and a plain bamboo dart adds nothing. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bambooDartDoesTwo(GameTestHelper helper) {
		shootPig(helper, DartType.BAMBOO, pig -> {
			check(pig.getMaxHealth() - pig.getHealth() == 2.0f, "2 damage, was " + (pig.getMaxHealth() - pig.getHealth()));
			check(pig.getActiveEffects().isEmpty() && !pig.isOnFire(), "no effect");
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void venomDartPoisons(GameTestHelper helper) {
		shootPig(helper, DartType.VENOM, pig -> check(pig.hasEffect(MobEffects.POISON), "Poison"));
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void numbingDartSlows(GameTestHelper helper) {
		shootPig(helper, DartType.NUMBING, pig -> check(pig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
				&& pig.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 1, "Slowness II"));
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void blindingDartBlinds(GameTestHelper helper) {
		shootPig(helper, DartType.BLINDING, pig -> {
			check(pig.hasEffect(MobEffects.BLINDNESS), "Blindness");
			check(pig.getAttributeValue(Attributes.FOLLOW_RANGE) <= Blowgun.BLIND_RANGE + 0.01,
					"it can only find a target within 3 blocks, follow range " + pig.getAttributeValue(Attributes.FOLLOW_RANGE));
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void emberDartBurns(GameTestHelper helper) {
		shootPig(helper, DartType.EMBER, pig -> check(pig.isOnFire(), "on fire"));
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void barbedDartBleeds(GameTestHelper helper) {
		shootPig(helper, DartType.BARBED, pig -> check(pig.hasEffect(ModEffects.BLEED), "Bleed"));
	}

	// ---- Hush ----

	/** Hit from 8+ blocks, a mob that wasn't after the shooter doesn't learn who hit it. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "blowgun_hush_far")
	public void hushFromAfar(GameTestHelper helper) {
		hush(helper, 10, false);
	}

	/** Control: from 3 blocks, it does. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "blowgun_hush_near")
	public void hushControlUpClose(GameTestHelper helper) {
		hush(helper, 3, true);
	}

	/**
	 * Test areas are fenced in, so a long shot can't be fired inside one. The dart is fired a short real flight
	 * into the pig, while its owner stands {@code distance} blocks back: Hush judges by the owner's distance.
	 */
	private static void hush(GameTestHelper helper, int distance, boolean noticed) {
		floor(helper, 3, 6);
		ServerPlayer player = player(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 4));
		player.moveTo(pig.getX(), pig.getY(), pig.getZ() - distance, 0, 0);
		Dart dart = new Dart(helper.getLevel(), player, new ItemStack(Blowgun.dart(DartType.BAMBOO)), new ItemStack(Blowgun.ITEM));
		dart.setPos(pig.getX(), pig.getY() + 0.5, pig.getZ() - 2);
		dart.shoot(0, 0, 1, BlowgunItem.SPEED, 0);
		helper.getLevel().addFreshEntity(dart);
		helper.succeedWhen(() -> {
			check(pig.getHealth() < pig.getMaxHealth(), "the dart hit the pig");
			check(player.distanceTo(pig) >= distance - 0.01, "control: the shooter is " + distance + " blocks back");
			check((pig.getLastHurtByMob() == player) == noticed,
					(noticed ? "from " + distance + " blocks it knows who hit it" : "from " + distance + " blocks it doesn't know who hit it")
							+ ", last hurt by " + pig.getLastHurtByMob());
		});
	}

	// ---- Choosing the dart ----

	private static DartType loaded(ServerPlayer player) {
		return BlowgunItem.selected(player.getMainHandItem());
	}

	/** The loaded type is blown first, even with another dart in the off hand. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void loadedTypeFiresFirst(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blowgun.ITEM));
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Blowgun.dart(DartType.BAMBOO), 5));
		player.getInventory().add(new ItemStack(Blowgun.dart(DartType.VENOM), 5));
		BlowgunItem.cycle(player, player.getMainHandItem(), 1);
		check(loaded(player) == DartType.VENOM, "next after the off-hand bamboo dart is venom, loaded " + loaded(player));
		blow(player, BlowgunItem.DRAW_TICKS);
		check(darts(helper, player).get(0).dartType() == DartType.VENOM, "the loaded venom dart was blown");
		check(player.getOffhandItem().getCount() == 5, "the off-hand bamboo darts weren't touched");
		helper.succeed();
	}

	/** Cycling only visits the types you carry, in order, and wraps round both ways. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void cycleSkipsAndWraps(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blowgun.ITEM));
		player.getInventory().add(new ItemStack(Blowgun.dart(DartType.BAMBOO), 3));
		player.getInventory().add(new ItemStack(Blowgun.dart(DartType.EMBER), 3));
		player.getInventory().add(new ItemStack(Blowgun.dart(DartType.BARBED), 3));
		ItemStack blowgun = player.getMainHandItem();
		StringBuilder seen = new StringBuilder();
		for (int i = 0; i < 4; i++) {
			BlowgunItem.cycle(player, blowgun, 1);
			seen.append(loaded(player)).append(' ');
		}
		BlowgunItem.cycle(player, blowgun, -1);
		seen.append(loaded(player));
		check(seen.toString().equals("EMBER BARBED BAMBOO EMBER BAMBOO"),
				"forward: ember, barbed, bamboo (wrap), ember; back: bamboo. Saw " + seen);
		helper.succeed();
	}

	/** Out of the loaded type, it blows the first dart it finds rather than refusing. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void outOfTheLoadedTypeFallsBack(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blowgun.ITEM));
		player.getMainHandItem().set(net.firstwemine1.weaponry.item.ModComponents.SELECTED_DART, DartType.VENOM.ordinal());
		player.getInventory().add(new ItemStack(Blowgun.dart(DartType.NUMBING), 2));
		blow(player, BlowgunItem.DRAW_TICKS);
		check(darts(helper, player).size() == 1 && darts(helper, player).get(0).dartType() == DartType.NUMBING,
				"with no venom darts it blew the numbing one");
		helper.succeed();
	}

	/** With no darts, cycling loads nothing. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void cycleWithNoDarts(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blowgun.ITEM));
		BlowgunItem.cycle(player, player.getMainHandItem(), 1);
		check(loaded(player) == null, "nothing loaded");
		helper.succeed();
	}

	// ---- Recipes ----

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void recipes(GameTestHelper helper) {
		net.minecraft.world.item.Item a = net.minecraft.world.item.Items.AIR;
		net.minecraft.world.item.Item b = net.minecraft.world.item.Items.BAMBOO;
		net.minecraft.world.item.Item x = net.minecraft.world.item.Items.STRING;
		ItemStack blowgun = TestCrafting.craft(helper, a, a, b, a, b, a, x, a, a);
		check(blowgun.is(Blowgun.ITEM), "bamboo on the diagonal with string makes a blowgun, made " + blowgun);
		ItemStack bamboo = TestCrafting.craft(helper, b, a, a, x, a, a, a, a, a);
		check(bamboo.is(Blowgun.dart(DartType.BAMBOO)) && bamboo.getCount() == 4, "bamboo over string makes 4 bamboo darts, made " + bamboo);
		net.minecraft.world.item.Item dart = Blowgun.dart(DartType.BAMBOO);
		for (DartType type : DartType.values()) {
			if (type.ingredient() == null) {
				continue;
			}
			ItemStack made = TestCrafting.craft(helper, dart, dart, dart, dart, type.ingredient(), a, a, a, a);
			check(made.is(Blowgun.dart(type)) && made.getCount() == 4, "4 bamboo darts and " + type.ingredient() + " make 4 " + type.id() + ", made " + made);
		}
		helper.succeed();
	}

}
