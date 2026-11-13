package net.firstwemine1.weaponry.test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponMaterial;
import net.firstwemine1.weaponry.item.WeaponType;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * The lance's Heavy Shaft (slower on foot), the pike's brace lock and the gauntlets' Combo. Each test
 * lets real server ticks run, so the abilities' tick hooks and the vanilla attack path are exercised.
 */
public class LancePikeGauntletsGameTest implements FabricGameTest {
	private static final ResourceLocation LANCE_ON_FOOT = Weaponry.id("lance_on_foot");
	private static final ResourceLocation PIKE_BRACE = Weaponry.id("pike_brace");
	private static final double EPSILON = 1.0e-4;

	// ---- Lance: Heavy Shaft ----

	@GameTest(template = EMPTY_STRUCTURE)
	public void lanceOnFootIsSlower(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		hold(player, new ItemStack(ModItems.get(WeaponType.LANCE, WeaponMaterial.IRON)));
		helper.runAfterDelay(2, () -> {
			AttributeModifier modifier = modifier(player, Attributes.ATTACK_SPEED, LANCE_ON_FOOT);
			check(modifier != null, "no on-foot attack speed penalty");
			checkNear(-0.2, modifier.amount(), "penalty amount (0.8 -> 0.6)");
			check(modifier.operation() == AttributeModifier.Operation.ADD_VALUE, "penalty is a flat -0.2");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void lanceMountedIsNotSlower(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		hold(player, new ItemStack(ModItems.get(WeaponType.LANCE, WeaponMaterial.IRON)));
		helper.runAfterDelay(2, () -> {
			double onFoot = player.getAttributeValue(Attributes.ATTACK_SPEED);
			Horse horse = helper.spawnWithNoFreeWill(EntityType.HORSE, new Vec3(1.5, 1, 1.5));
			check(player.startRiding(horse, true), "player mounts the horse");
			helper.runAfterDelay(2, () -> {
				check(modifier(player, Attributes.ATTACK_SPEED, LANCE_ON_FOOT) == null, "penalty still on while mounted");
				checkNear(onFoot + 0.2, player.getAttributeValue(Attributes.ATTACK_SPEED), "mounted attack speed");
				player.stopRiding();
				helper.runAfterDelay(2, () -> {
					check(modifier(player, Attributes.ATTACK_SPEED, LANCE_ON_FOOT) != null, "penalty back after dismounting");
					helper.succeed();
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void lancePenaltyLeavesWithTheLance(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		hold(player, new ItemStack(ModItems.get(WeaponType.LANCE, WeaponMaterial.IRON)));
		helper.runAfterDelay(2, () -> {
			check(modifier(player, Attributes.ATTACK_SPEED, LANCE_ON_FOOT) != null, "penalty on with the lance");
			hold(player, new ItemStack(Items.IRON_SWORD));
			helper.runAfterDelay(2, () -> {
				check(modifier(player, Attributes.ATTACK_SPEED, LANCE_ON_FOOT) == null, "penalty stayed after switching to a sword");
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void otherWeaponsHaveNoLancePenalty(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		hold(player, new ItemStack(ModItems.get(WeaponType.PIKE, WeaponMaterial.IRON)));
		helper.runAfterDelay(2, () -> {
			check(modifier(player, Attributes.ATTACK_SPEED, LANCE_ON_FOOT) == null, "a pike got the lance penalty");
			helper.succeed();
		});
	}

	// ---- Pike: brace lock ----

	@GameTest(template = EMPTY_STRUCTURE)
	public void pikeBraceLocksMovementAndJump(GameTestHelper helper) {
		ServerPlayer player = bracer(helper);
		double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		double jump = player.getAttributeValue(Attributes.JUMP_STRENGTH);
		check(speed > 0 && jump > 0, "player can move before bracing");
		player.setShiftKeyDown(true);
		helper.runAfterDelay(10, () -> {
			checkNear(0, player.getAttributeValue(Attributes.MOVEMENT_SPEED), "movement speed while braced");
			checkNear(0, player.getAttributeValue(Attributes.JUMP_STRENGTH), "jump strength while braced");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void pikeBraceWaitsAQuarterSecond(GameTestHelper helper) {
		ServerPlayer player = bracer(helper);
		player.setShiftKeyDown(true);
		// Brief stops while sneak-walking mustn't root the player: 3 ticks is under the 5-tick delay.
		helper.runAfterDelay(3, () -> {
			check(modifier(player, Attributes.MOVEMENT_SPEED, PIKE_BRACE) == null, "braced before 0.25 s");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void pikeBraceReleasesOnStandingUp(GameTestHelper helper) {
		ServerPlayer player = bracer(helper);
		double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		double jump = player.getAttributeValue(Attributes.JUMP_STRENGTH);
		player.setShiftKeyDown(true);
		helper.runAfterDelay(10, () -> {
			check(modifier(player, Attributes.MOVEMENT_SPEED, PIKE_BRACE) != null, "braced");
			player.setShiftKeyDown(false);
			helper.runAfterDelay(2, () -> {
				checkNear(speed, player.getAttributeValue(Attributes.MOVEMENT_SPEED), "movement speed after bracing");
				checkNear(jump, player.getAttributeValue(Attributes.JUMP_STRENGTH), "jump strength after bracing");
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void pikeBraceReleasesOnSwitchingItems(GameTestHelper helper) {
		ServerPlayer player = bracer(helper);
		player.setShiftKeyDown(true);
		helper.runAfterDelay(10, () -> {
			check(modifier(player, Attributes.MOVEMENT_SPEED, PIKE_BRACE) != null, "braced");
			hold(player, new ItemStack(Items.IRON_SWORD));
			helper.runAfterDelay(2, () -> {
				check(modifier(player, Attributes.MOVEMENT_SPEED, PIKE_BRACE) == null, "still rooted after switching items");
				check(modifier(player, Attributes.JUMP_STRENGTH, PIKE_BRACE) == null, "still can't jump after switching items");
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void pikeNoBraceWithoutSneaking(GameTestHelper helper) {
		ServerPlayer player = bracer(helper);
		helper.runAfterDelay(10, () -> {
			check(modifier(player, Attributes.MOVEMENT_SPEED, PIKE_BRACE) == null, "braced without sneaking");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void pikeNoBraceInTheAir(GameTestHelper helper) {
		ServerPlayer player = bracer(helper);
		player.setOnGround(false);
		player.setShiftKeyDown(true);
		helper.runAfterDelay(10, () -> {
			check(modifier(player, Attributes.MOVEMENT_SPEED, PIKE_BRACE) == null, "braced in mid-air");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void pikeNoBraceWhileMounted(GameTestHelper helper) {
		ServerPlayer player = bracer(helper);
		Horse horse = helper.spawnWithNoFreeWill(EntityType.HORSE, new Vec3(1.5, 1, 1.5));
		check(player.startRiding(horse, true), "player mounts the horse");
		player.setShiftKeyDown(true);
		// Vanilla dismounts a sneaking rider once it ticks the player (on newer versions the mock player
		// is ticked); after that the brace may rightly engage. What matters: never braced while riding.
		for (int tick = 1; tick <= 10; tick++) {
			helper.runAfterDelay(tick, () -> check(!player.isPassenger()
					|| modifier(player, Attributes.MOVEMENT_SPEED, PIKE_BRACE) == null, "braced on a horse"));
		}
		helper.runAfterDelay(11, helper::succeed);
	}

	// ---- Gauntlets: Combo ----

	/** Five full-charge hits 5 ticks apart: +0, +0.5, +1, +1.5, +2, then capped at +2. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void gauntletsComboBuildsAndCaps(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		hold(player, new ItemStack(ModItems.get(WeaponType.GAUNTLETS, WeaponMaterial.IRON)));
		float[] expectedBonus = { 0, 0.5f, 1.0f, 1.5f, 2.0f, 2.0f };
		hitSeries(helper, player, expectedBonus, 5, 1.0f, helper::succeed);
	}

	/** Golden gauntlets: ability numbers ×1.5, so +0.75 per stack. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void gauntletsGoldenComboIsStronger(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		hold(player, new ItemStack(ModItems.get(WeaponType.GAUNTLETS, WeaponMaterial.GOLDEN)));
		float[] expectedBonus = { 0, 0.75f, 1.5f };
		hitSeries(helper, player, expectedBonus, 5, 1.0f, helper::succeed);
	}

	/** More than 1 s between hits: the combo is gone. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void gauntletsComboExpires(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		hold(player, new ItemStack(ModItems.get(WeaponType.GAUNTLETS, WeaponMaterial.IRON)));
		hitSeries(helper, player, new float[] { 0, 0.5f }, 5, 1.0f, () ->
				helper.runAfterDelay(25, () ->
						hitSeries(helper, player, new float[] { 0 }, 5, 1.0f, helper::succeed)));
	}

	/** A weak hit breaks the combo. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void gauntletsWeakHitResets(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		hold(player, new ItemStack(ModItems.get(WeaponType.GAUNTLETS, WeaponMaterial.IRON)));
		hitSeries(helper, player, new float[] { 0, 0.5f, 1.0f }, 5, 1.0f, () -> {
			Cow cow = target(helper, 0);
			setCharge(player, 0.2f);
			player.attack(cow);
			helper.runAfterDelay(2, () ->
					hitSeries(helper, player, new float[] { 0 }, 5, 1.0f, helper::succeed));
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void gauntletsTooltipNamesCombo(GameTestHelper helper) {
		List<String> lines = WeaponType.GAUNTLETS.ability().description();
		check(!lines.isEmpty() && lines.get(0).startsWith("Combo:"), "gauntlets tooltip starts with its name: " + lines);
		helper.succeed();
	}

	// ---- Helpers ----

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		Vec3 pos = helper.absoluteVec(new Vec3(1.5, 1, 1.5));
		player.moveTo(pos.x, pos.y, pos.z, 0, 0);
		return player;
	}

	/** Standing still on the ground with a pike, not yet sneaking. */
	private static ServerPlayer bracer(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		hold(player, new ItemStack(ModItems.get(WeaponType.PIKE, WeaponMaterial.IRON)));
		player.setOnGround(true);
		return player;
	}

	private static void hold(ServerPlayer player, ItemStack stack) {
		player.getInventory().selected = 0;
		player.getInventory().items.set(0, stack);
	}

	private static Cow target(GameTestHelper helper, int index) {
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(1.5 + index % 4, 1, 3.5 + index / 4));
		cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
		cow.setHealth(100);
		return cow;
	}

	/**
	 * Hits a fresh cow every {@code spacing} ticks (so hurt cooldowns don't interfere) and checks each
	 * hit's damage is the first hit's plus {@code expectedBonus[i]}. The first entry must be 0: it sets
	 * the baseline, which keeps the test independent of how much the weapon itself deals.
	 */
	private static void hitSeries(GameTestHelper helper, ServerPlayer player, float[] expectedBonus, int spacing,
			float charge, Runnable then) {
		List<Float> dealt = new ArrayList<>();
		hitNext(helper, player, expectedBonus, spacing, charge, dealt, then);
	}

	private static void hitNext(GameTestHelper helper, ServerPlayer player, float[] expectedBonus, int spacing,
			float charge, List<Float> dealt, Runnable then) {
		int i = dealt.size();
		Cow cow = target(helper, i);
		setCharge(player, charge);
		player.attack(cow);
		float damage = 100 - cow.getHealth();
		check(damage > 0, "hit " + i + " did no damage");
		dealt.add(damage);
		float bonus = damage - dealt.get(0);
		if (Math.abs(bonus - expectedBonus[i]) > EPSILON) {
			throw new GameTestAssertException("hit " + i + ": bonus " + bonus + ", expected " + expectedBonus[i] + " (damage " + dealt + ")");
		}
		if (i + 1 == expectedBonus.length) {
			then.run();
		} else {
			helper.runAfterDelay(spacing, () -> hitNext(helper, player, expectedBonus, spacing, charge, dealt, then));
		}
	}

	/** Sets how far the attack has charged (0-1) by moving the player's attack-strength ticker. */
	private static void setCharge(ServerPlayer player, float charge) {
		float delay = player.getCurrentItemAttackStrengthDelay();
		try {
			Field ticker = LivingEntity.class.getDeclaredField("attackStrengthTicker");
			ticker.setAccessible(true);
			ticker.setInt(player, Math.max(0, (int) Math.ceil(charge * delay - 0.5f)));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		float actual = player.getAttackStrengthScale(0.5f);
		check(charge >= 0.9f ? actual > 0.9f : actual < 0.9f, "charge set to " + actual + ", wanted " + charge);
	}

	private static AttributeModifier modifier(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id) {
		AttributeInstance instance = player.getAttribute(attribute);
		return instance == null ? null : instance.getModifier(id);
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new GameTestAssertException(message);
		}
	}

	private static void checkNear(double expected, double actual, String what) {
		check(Math.abs(expected - actual) < EPSILON, what + ": expected " + expected + ", got " + actual);
	}
}
