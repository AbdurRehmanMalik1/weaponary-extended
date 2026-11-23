package net.firstwemine1.weaponry.test;

import java.lang.reflect.Field;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.caltrops.Caltrops;
import net.firstwemine1.weaponry.caltrops.CaltropsBlock;
import net.firstwemine1.weaponry.caltrops.ThrownCaltrops;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Caltrops: landing, placing, the spikes, Tread Lightly, wearing out, breaking, the recipe, and mobs walking around them. */
public class CaltropsGameTest implements FabricGameTest {
	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new GameTestAssertException(message);
		}
	}

	/** A stone floor from (0, 0, 0) to (size - 1, 0, size - 1), relative to the test. */
	private static void floor(GameTestHelper helper, int sizeX, int sizeZ) {
		for (int x = 0; x < sizeX; x++) {
			for (int z = 0; z < sizeZ; z++) {
				helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
	}

	private static ServerPlayer player(GameTestHelper helper, BlockPos at) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(at));
		player.moveTo(pos.x, pos.y, pos.z, 0, 0);
		// A player who just joined can't be hurt for 3 seconds; these tests need hurting to count.
		try {
			Field field = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			field.setAccessible(true);
			field.setInt(player, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return player;
	}

	private static double stuckMultiplierX(Entity entity) {
		try {
			Field field = Entity.class.getDeclaredField("stuckSpeedMultiplier");
			field.setAccessible(true);
			return ((Vec3) field.get(entity)).x;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	// ---- Landing and placing ----

	/** A thrown caltrop that lands on the ground becomes a patch there, and the projectile is gone. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void thrownCaltropLandsAsAPatch(GameTestHelper helper) {
		floor(helper, 3, 3);
		ThrownCaltrops thrown = new ThrownCaltrops(Caltrops.THROWN, helper.getLevel());
		Vec3 start = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 4, 1)));
		thrown.setPos(start);
		thrown.setDeltaMovement(0, -0.4, 0);
		helper.getLevel().addFreshEntity(thrown);
		helper.succeedWhen(() -> {
			check(helper.getBlockState(new BlockPos(1, 1, 1)).is(Caltrops.BLOCK), "the caltrop became a patch where it landed");
			check(thrown.isRemoved(), "the thrown caltrop is gone");
		});
	}

	/** Thrown by a player at 45 degrees, it lands about 8 blocks away, and the stack shrinks by one. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "caltrops_throw", timeoutTicks = 100)
	public void playerThrowsAbout8Blocks(GameTestHelper helper) {
		floor(helper, 3, 16);
		ServerPlayer player = player(helper, new BlockPos(1, 1, 1));
		player.setXRot(-45);
		player.setYRot(0);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Caltrops.ITEM, 16));
		Caltrops.ITEM.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		check(player.getMainHandItem().getCount() == 15, "throwing uses one caltrop, left " + player.getMainHandItem().getCount());
		helper.succeedWhen(() -> {
			int landed = -1;
			for (int z = 0; z < 16; z++) {
				if (helper.getBlockState(new BlockPos(1, 1, z)).is(Caltrops.BLOCK)) {
					landed = z;
				}
			}
			check(landed >= 0, "the thrown caltrop landed as a patch");
			int distance = landed - 1;
			check(distance >= 6 && distance <= 11, "thrown at 45 degrees it lands about 8 blocks away, landed " + distance);
		});
	}

	/** Sneak + use drops the caltrop as a patch at your feet instead of throwing it. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void sneakUsePlacesAtFeet(GameTestHelper helper) {
		floor(helper, 3, 3);
		ServerPlayer player = player(helper, new BlockPos(1, 1, 1));
		player.setShiftKeyDown(true);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Caltrops.ITEM, 4));
		Caltrops.ITEM.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		check(helper.getBlockState(new BlockPos(1, 1, 1)).is(Caltrops.BLOCK), "sneak + use put the patch at the player's feet");
		check(player.getMainHandItem().getCount() == 3, "it used one caltrop");
		check(helper.getLevel().getEntitiesOfClass(ThrownCaltrops.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(8)).isEmpty(),
				"nothing was thrown");
		helper.succeed();
	}

	/** With no ground below (a gap), sneak + use places nothing and keeps the caltrop. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void noPatchWithoutGround(GameTestHelper helper) {
		helper.setBlock(new BlockPos(1, 0, 1), Blocks.AIR);
		ServerPlayer player = player(helper, new BlockPos(1, 1, 1));
		player.setShiftKeyDown(true);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Caltrops.ITEM, 4));
		Caltrops.ITEM.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		check(!helper.getBlockState(new BlockPos(1, 1, 1)).is(Caltrops.BLOCK), "no patch without ground under it");
		check(player.getMainHandItem().getCount() == 4, "the caltrop is kept");
		helper.succeed();
	}

	// ---- The spikes ----

	/** A pig in the patch is hurt and slowed to 40%, and the patch counts the hit. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void spikesHurtAndSlow(GameTestHelper helper) {
		floor(helper, 3, 3);
		BlockPos at = new BlockPos(1, 1, 1);
		helper.setBlock(at, Caltrops.BLOCK);
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, at);
		BlockState state = helper.getBlockState(at);
		state.entityInside(helper.getLevel(), helper.absolutePos(at), pig);
		check(pig.getHealth() == pig.getMaxHealth() - CaltropsBlock.DAMAGE, "the spikes did 2 damage, health " + pig.getHealth());
		check(Math.abs(stuckMultiplierX(pig) - 0.4) < 1e-6, "slowed to 40%, multiplier " + stuckMultiplierX(pig));
		check(helper.getBlockState(at).getValue(CaltropsBlock.CHARGES) == CaltropsBlock.MAX_CHARGES - 1, "the hit used up one caltrop");
		check(pig.getLastDamageSource() != null && pig.getLastDamageSource().is(Caltrops.DAMAGE), "hurt by the caltrops damage type");
		helper.succeed();
	}

	/** Standing in the patch, a pig is hurt at most once every half second (10 ticks). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void spikesAtMostTwiceASecond(GameTestHelper helper) {
		floor(helper, 3, 3);
		BlockPos at = new BlockPos(1, 1, 1);
		helper.setBlock(at, Caltrops.BLOCK);
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, at);
		helper.onEachTick(() -> {
			BlockState state = helper.getBlockState(at);
			if (state.is(Caltrops.BLOCK)) {
				state.entityInside(helper.getLevel(), helper.absolutePos(at), pig);
			}
		});
		helper.runAtTickTime(21, () -> {
			// Ticks 0..20: hits at 0, 10 and 20 at most.
			int hits = CaltropsBlock.MAX_CHARGES - helper.getBlockState(at).getValue(CaltropsBlock.CHARGES);
			check(hits >= 2 && hits <= 3, "about one hit per half second over a second, counted " + hits);
			helper.succeed();
		});
	}

	/** Four charges: each hit uses one up (4, 3, 2, 1 left), then the patch is gone, and it drops nothing. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void fourChargesThenGone(GameTestHelper helper) {
		floor(helper, 3, 3);
		BlockPos at = new BlockPos(1, 1, 1);
		helper.setBlock(at, Caltrops.BLOCK);
		check(helper.getBlockState(at).getValue(CaltropsBlock.CHARGES) == 4, "a new patch holds 4 caltrops");
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, at);
		StringBuilder seen = new StringBuilder("4");
		helper.onEachTick(() -> {
			pig.heal(10);   // keep it alive: a pig has 10 health
			BlockState state = helper.getBlockState(at);
			if (state.is(Caltrops.BLOCK)) {
				state.entityInside(helper.getLevel(), helper.absolutePos(at), pig);
			}
			// Recorded every tick, whatever removed the caltrop (this call or the pig's own tick).
			BlockState after = helper.getBlockState(at);
			String now = after.is(Caltrops.BLOCK) ? String.valueOf(after.getValue(CaltropsBlock.CHARGES)) : "gone";
			if (!seen.toString().endsWith(now)) {
				seen.append(' ').append(now);
			}
		});
		helper.succeedWhen(() -> {
			check(seen.toString().equals("4 3 2 1 gone"), "one caltrop used per hit, saw " + seen);
			helper.assertItemEntityNotPresent(Caltrops.ITEM, at, 2);
		});
	}

	/** Tread Lightly: a sneaking player is neither hurt nor slowed. The control, not sneaking, is hurt. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void sneakingPlayerTreadsLightly(GameTestHelper helper) {
		floor(helper, 3, 3);
		BlockPos at = new BlockPos(1, 1, 1);
		helper.setBlock(at, Caltrops.BLOCK);
		ServerPlayer player = player(helper, at);
		BlockState state = helper.getBlockState(at);

		player.setShiftKeyDown(true);
		state.entityInside(helper.getLevel(), helper.absolutePos(at), player);
		check(player.getHealth() == player.getMaxHealth(), "a sneaking player isn't hurt, health " + player.getHealth());
		check(stuckMultiplierX(player) == 0, "a sneaking player isn't slowed");

		player.setShiftKeyDown(false);
		state.entityInside(helper.getLevel(), helper.absolutePos(at), player);
		check(player.getHealth() < player.getMaxHealth(), "control: the same player not sneaking is hurt");
		helper.succeed();
	}

	/** Something above the spikes (jumping, flying) isn't hit. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void onlyDownAtTheSpikes(GameTestHelper helper) {
		floor(helper, 3, 3);
		BlockPos at = new BlockPos(1, 1, 1);
		helper.setBlock(at, Caltrops.BLOCK);
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, at);
		Vec3 above = Vec3.atBottomCenterOf(helper.absolutePos(at)).add(0, 0.6, 0);
		pig.setPos(above);
		helper.getBlockState(at).entityInside(helper.getLevel(), helper.absolutePos(at), pig);
		check(pig.getHealth() == pig.getMaxHealth(), "a pig 0.6 blocks up isn't hit");
		helper.succeed();
	}

	// ---- Setting it down close by ----

	private static InteractionResult useOnGround(GameTestHelper helper, ServerPlayer player, BlockPos ground) {
		BlockPos world = helper.absolutePos(ground);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(world).add(0, 0.5, 0), Direction.UP, world, false);
		return Caltrops.ITEM.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
	}

	/** Used on the ground right next to the player, the patch is set down there, not thrown. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void closeByIsSetDown(GameTestHelper helper) {
		floor(helper, 6, 3);
		ServerPlayer player = player(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Caltrops.ITEM, 4));
		InteractionResult result = useOnGround(helper, player, new BlockPos(2, 0, 1));
		check(result.consumesAction(), "using it on the ground next to you is handled, was " + result);
		check(helper.getBlockState(new BlockPos(2, 1, 1)).is(Caltrops.BLOCK), "the patch is set down on that spot");
		check(player.getMainHandItem().getCount() == 3, "it used one caltrop");
		check(helper.getLevel().getEntitiesOfClass(ThrownCaltrops.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(8)).isEmpty(),
				"nothing was thrown");
		helper.succeed();
	}

	/** Used on ground further away, it isn't set down there: the use passes on to the throw. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void furtherAwayIsThrown(GameTestHelper helper) {
		floor(helper, 6, 3);
		ServerPlayer player = player(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Caltrops.ITEM, 4));
		InteractionResult result = useOnGround(helper, player, new BlockPos(4, 0, 1));
		check(result == InteractionResult.PASS, "3 blocks away it isn't set down (the throw takes over), was " + result);
		check(!helper.getBlockState(new BlockPos(4, 1, 1)).is(Caltrops.BLOCK), "no patch set down 3 blocks away");
		check(player.getMainHandItem().getCount() == 4, "nothing used by the click itself");
		helper.succeed();
	}

	// ---- Breaking, recipe ----

	/** Breaking a used patch (fewer than 4 left) ruins it: nothing drops. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void breakingAUsedPatchRuinsIt(GameTestHelper helper) {
		floor(helper, 3, 3);
		BlockPos at = new BlockPos(1, 1, 1);
		helper.setBlock(at, Caltrops.BLOCK.defaultBlockState().setValue(CaltropsBlock.CHARGES, 3));
		helper.getLevel().destroyBlock(helper.absolutePos(at), true);
		helper.runAtTickTime(5, () -> {
			check(helper.getBlockState(at).isAir(), "the patch is broken");
			helper.assertItemEntityNotPresent(Caltrops.ITEM, at, 2);
			helper.succeed();
		});
	}

	/** Breaking an untouched patch (all 4 left) picks the caltrop back up. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void breakingGivesItBack(GameTestHelper helper) {
		floor(helper, 3, 3);
		BlockPos at = new BlockPos(1, 1, 1);
		helper.setBlock(at, Caltrops.BLOCK);
		helper.getLevel().destroyBlock(helper.absolutePos(at), true);
		helper.succeedWhen(() -> helper.assertItemEntityPresent(Caltrops.ITEM, at, 2));
	}

	/** Five iron nuggets in an X make four caltrops. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void recipeMakesFour(GameTestHelper helper) {
		RecipeHolder<?> recipe = helper.getLevel().getRecipeManager().byKey(Weaponry.id(Caltrops.ID))
				.orElseThrow(() -> new GameTestAssertException("no weaponry:caltrops recipe"));
		ItemStack result = recipe.value().getResultItem(helper.getLevel().registryAccess());
		check(result.is(Caltrops.ITEM) && result.getCount() == 4, "the recipe makes 4 caltrops, made " + result);
		helper.succeed();
	}

	// ---- Mobs walk around them ----

	/**
	 * A 7x7 floor split by a line of caltrops at x = 3 with one gap at z = 6. A pig at (1, 3) planning a walk to
	 * (5, 3) goes round through the gap, never over the spikes.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void mobsPathAround(GameTestHelper helper) {
		Pig pig = layout(helper, true);
		// The pathfinder only plans for a mob standing on the ground: give it a few ticks to land.
		helper.runAtTickTime(10, () -> {
		Path path = plan(helper, pig);
		check(path != null && path.canReach(), "the pig can still get there, round the line");
		// World positions throughout: the test area may be rotated.
		for (int i = 0; i < path.getNodeCount(); i++) {
			Node node = path.getNode(i);
			BlockPos world = new BlockPos(node.x, node.y, node.z);
			check(!helper.getLevel().getBlockState(world).is(Caltrops.BLOCK), "the path steps on caltrops at " + world);
		}
		check(path.getNodeCount() > 5, "it took the long way round, " + path.getNodeCount() + " steps");
		helper.succeed();
		});
	}

	/** Control: the same walk with no caltrops goes straight across x = 3 near z = 3. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void mobsPathAroundControl(GameTestHelper helper) {
		Pig pig = layout(helper, false);
		helper.runAtTickTime(10, () -> {
		Path path = plan(helper, pig);
		check(path != null && path.canReach(), "control: the pig can get there");
		// World positions throughout: the test area may be rotated.
		boolean straight = false;
		for (int i = 0; i < path.getNodeCount(); i++) {
			BlockPos world = new BlockPos(path.getNode(i).x, path.getNode(i).y, path.getNode(i).z);
			for (int z = 0; z <= 5; z++) {
				straight |= world.equals(helper.absolutePos(new BlockPos(3, 1, z)));
			}
		}
		check(straight, "control: with no caltrops the path crosses the line's spot, away from the gap");
		helper.succeed();
		});
	}

	private static Pig layout(GameTestHelper helper, boolean caltrops) {
		floor(helper, 7, 7);
		if (caltrops) {
			for (int z = 0; z <= 5; z++) {
				helper.setBlock(new BlockPos(3, 1, z), Caltrops.BLOCK);
			}
		}
		return helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 3));
	}

	private static Path plan(GameTestHelper helper, Pig pig) {
		check(pig.onGround(), "control: the pig is standing on the floor");
		return pig.getNavigation().createPath(helper.absolutePos(new BlockPos(5, 1, 3)), 0);
	}
}
