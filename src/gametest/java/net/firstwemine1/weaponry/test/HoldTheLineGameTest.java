package net.firstwemine1.weaponry.test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.barricade.Barricade;
import net.firstwemine1.weaponry.barricade.BarricadeBlock;
import net.firstwemine1.weaponry.buckler.Buckler;
import net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise;
import net.firstwemine1.weaponry.chevaldefrise.ChevalDeFriseBlock;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.firstwemine1.weaponry.pavise.Pavise;
import net.firstwemine1.weaponry.pavise.PaviseBlock;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * 3.0.0 Hold the Line: the buckler, pavise, barricade and cheval de frise. World axes throughout (the tests aren't
 * rotated): the player stands at (4, 1, 1) facing +Z (south), and things are placed at (4, 1, 4) in front of it. The
 * empty test structure is walled with barriers at 8, so everything stays within 0 to 7.
 */
public class HoldTheLineGameTest implements FabricGameTest {
	private static final BlockPos AT = new BlockPos(4, 1, 4);

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new GameTestAssertException(message);
		}
	}

	private static void floor(GameTestHelper helper) {
		for (int x = 0; x < 9; x++) {
			for (int z = 0; z < 9; z++) {
				helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
	}

	/** A server player in the test level, joined through a connection that goes nowhere (1.19.2 has no helper for it). */
	private static ServerPlayer mockPlayer(GameTestHelper helper) {
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				new GameProfile(UUID.randomUUID(), "test-mock-player"), null) {
			@Override
			public boolean isSpectator() {
				return false;
			}
		};
		// Sets player.connection; packets queue on a connection with no channel.
		new ServerGamePacketListenerImpl(helper.getLevel().getServer(), new Connection(PacketFlow.SERVERBOUND), player);
		helper.getLevel().addNewPlayer(player);
		return player;
	}

	/** A survival player at {@code at}, facing +Z (world south), who can be hurt straight away. */
	private static ServerPlayer player(GameTestHelper helper, BlockPos at) {
		ServerPlayer player = mockPlayer(helper);
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(at));
		player.moveTo(pos.x, pos.y, pos.z, 0, 0);
		set(ServerPlayer.class, player, "spawnInvulnerableTime", 0);
		return player;
	}

	private static void set(Class<?> owner, Object target, String name, int value) {
		try {
			Field field = owner.getDeclaredField(name);
			field.setAccessible(true);
			field.setInt(target, value);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** How long (ticks) {@code item} was put on cooldown for, read from the player's cooldown table. */
	private static int cooldownLength(ServerPlayer player, Item item) {
		try {
			Field table = ItemCooldowns.class.getDeclaredField("cooldowns");
			table.setAccessible(true);
			Object instance = ((Map<?, ?>) table.get(player.getCooldowns())).get(item);
			check(instance != null, item + " is on cooldown");
			Field start = instance.getClass().getDeclaredField("startTime");
			Field end = instance.getClass().getDeclaredField("endTime");
			start.setAccessible(true);
			end.setAccessible(true);
			return end.getInt(instance) - start.getInt(instance);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Uses {@code stack} on the top of the floor block under {@code at}, as {@code player}. */
	private static void placeOnFloor(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos at) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockPos floor = helper.absolutePos(at.below());
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
		stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
	}

	private static Arrow arrow(GameTestHelper helper, Vec3 from, Vec3 velocity) {
		Arrow arrow = new Arrow(helper.getLevel(), from.x, from.y, from.z);
		arrow.setDeltaMovement(velocity);
		helper.getLevel().addFreshEntity(arrow);
		return arrow;
	}

	private static List<ItemEntity> drops(GameTestHelper helper, Item item) {
		AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(10);
		return helper.getLevel().getEntitiesOfClass(ItemEntity.class, area, drop -> drop.getItem().is(item));
	}

	private static int count(List<ItemEntity> drops) {
		return drops.stream().mapToInt(drop -> drop.getItem().getCount()).sum();
	}

	private static void recipe(GameTestHelper helper, String id) {
		check(helper.getLevel().getRecipeManager().byKey(Weaponry.id(id)).isPresent(), "recipe " + id);
	}

	// ---- Buckler ----

	private static ServerPlayer withBuckler(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = player(helper, AT);
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Buckler.ITEM));
		return player;
	}

	private static void raise(ServerPlayer player) {
		player.getItemInHand(InteractionHand.OFF_HAND).use(player.level, player, InteractionHand.OFF_HAND);
		check(player.isUsingItem(), "control: the buckler is raised");
	}

	/** Durability 200, a 0.4 s window, and the recipes for all four. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bucklerStatsAndRecipes(GameTestHelper helper) {
		ItemStack buckler = new ItemStack(Buckler.ITEM);
		check(buckler.getMaxDamage() == 200, "durability 200, was " + buckler.getMaxDamage());
		check(buckler.getUseDuration() == 8, "the deflect lasts 0.4 s (8 ticks)");
		check(Buckler.ITEM.isValidRepairItem(buckler, new ItemStack(Items.IRON_INGOT)), "repaired with iron");
		for (String id : List.of(Buckler.ID, Pavise.ID, Barricade.ID, ChevalDeFrise.ID)) {
			recipe(helper, id);
		}
		helper.succeed();
	}

	/** A frontal melee hit: cancelled, the attacker knocked back and dazed for 2 s, 1 durability, the buckler lowered. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bucklerCatchesAFrontalHit(GameTestHelper helper) {
		ServerPlayer player = withBuckler(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, AT);
		pig.moveTo(player.getX(), player.getY(), player.getZ() + 1.5, 180, 0);
		raise(player);
		boolean hurt = player.hurt(DamageSource.mobAttack(pig), 4.0f);
		check(!hurt && player.getHealth() == player.getMaxHealth(), "the caught hit does no damage");
		check(!player.isUsingItem(), "a melee catch lowers the buckler");
		check(player.getOffhandItem().getDamageValue() == 1, "a catch costs 1 durability");
		check(pig.getDeltaMovement().z > 0, "the attacker is knocked back, away from the player");
		check(pig.hasEffect(ModEffects.DAZE) && pig.getEffect(ModEffects.DAZE).getDuration() == Buckler.DAZE_TICKS,
				"the attacker is dazed for 2 s");
		check(cooldownLength(player, Buckler.ITEM) == Buckler.COOLDOWN, "then a 1 s cooldown");
		helper.succeed();
	}

	/** A hit from behind lands. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bucklerNotFromBehind(GameTestHelper helper) {
		ServerPlayer player = withBuckler(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, AT);
		pig.moveTo(player.getX(), player.getY(), player.getZ() - 1.5, 0, 0);
		raise(player);
		check(player.hurt(DamageSource.mobAttack(pig), 4.0f), "a hit from behind lands");
		check(player.getOffhandItem().getDamageValue() == 0, "no durability used");
		helper.succeed();
	}

	/** An arrow from the front bounces off and costs 1 durability; the buckler stays up. One from behind hits. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bucklerStopsArrowsFromTheFront(GameTestHelper helper) {
		ServerPlayer player = withBuckler(helper);
		raise(player);
		Arrow front = new Arrow(helper.getLevel(), player.getX(), player.getY() + 1, player.getZ() + 1);
		check(!player.hurt(DamageSource.arrow(front, null), 3.0f), "an arrow from the front is stopped");
		check(player.isUsingItem(), "and the buckler stays up");
		check(player.getOffhandItem().getDamageValue() == 1, "1 durability");
		Arrow back = new Arrow(helper.getLevel(), player.getX(), player.getY() + 1, player.getZ() - 1);
		check(player.hurt(DamageSource.arrow(back, null), 3.0f), "an arrow from behind hits");
		helper.succeed();
	}

	/** Knocked Aside: an axe hit lands in full and the buckler goes on a 5 s cooldown. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bucklerKnockedAsideByAnAxe(GameTestHelper helper) {
		ServerPlayer player = withBuckler(helper);
		Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, AT);
		zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
		zombie.moveTo(player.getX(), player.getY(), player.getZ() + 1.5, 180, 0);
		raise(player);
		check(player.hurt(DamageSource.mobAttack(zombie), 4.0f), "the axe hit lands");
		// Control: the same hit on a player without a buckler (mob damage scales with difficulty).
		ServerPlayer control = player(helper, new BlockPos(4, 1, 1));
		control.hurt(DamageSource.mobAttack(zombie), 4.0f);
		check(player.getHealth() == control.getHealth() && player.getHealth() < player.getMaxHealth(),
				"in full: health " + player.getHealth() + ", without a buckler " + control.getHealth());
		check(!player.isUsingItem(), "the buckler is knocked down");
		check(cooldownLength(player, Buckler.ITEM) == Buckler.KNOCKED_ASIDE_COOLDOWN, "for 5 s");
		check(player.getOffhandItem().getDamageValue() == 0, "no catch, no durability");
		helper.succeed();
	}

	// ---- Pavise ----

	private static BlockPos placePavise(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = player(helper, new BlockPos(4, 1, 1));
		placeOnFloor(helper, player, new ItemStack(Pavise.ITEM), AT);
		player.moveTo(Vec3.atCenterOf(helper.absolutePos(new BlockPos(0, 1, 0))));
		BlockState lower = helper.getBlockState(AT);
		check(lower.is(Pavise.BLOCK) && lower.getValue(PaviseBlock.HALF) == DoubleBlockHalf.LOWER, "the lower half is placed");
		check(lower.getValue(PaviseBlock.FACING) == Direction.SOUTH, "facing away from the player, was " + lower.getValue(PaviseBlock.FACING));
		BlockState upper = helper.getBlockState(AT.above());
		check(upper.is(Pavise.BLOCK) && upper.getValue(PaviseBlock.HALF) == DoubleBlockHalf.UPPER, "the upper half is placed");
		return helper.absolutePos(AT);
	}

	/** An arrow shot at the front sticks in it and counts as one hit. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void paviseTakesArrows(GameTestHelper helper) {
		BlockPos pos = placePavise(helper);
		Arrow shot = arrow(helper, Vec3.atCenterOf(pos).add(0, 0.2, 2.5), new Vec3(0, 0, -1.5));
		helper.succeedWhen(() -> {
			check(helper.getLevel().getBlockState(pos).getValue(PaviseBlock.WEAR) == 1, "one hit counted");
			check(shot.getZ() > pos.getZ() + 0.75, "the arrow stopped at the panel, z " + shot.getZ());
		});
	}

	/** The 24th hit breaks it, both halves, and nothing drops. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void paviseWearsOut(GameTestHelper helper) {
		BlockPos pos = placePavise(helper);
		Arrow arrow = new Arrow(helper.getLevel(), pos.getX(), pos.getY(), pos.getZ());
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos.above()), Direction.SOUTH, pos.above(), false);
		for (int i = 1; i < PaviseBlock.MAX_HITS; i++) {
			BlockState state = helper.getLevel().getBlockState(pos.above());
			state.onProjectileHit(helper.getLevel(), state, hit, arrow);
		}
		check(helper.getLevel().getBlockState(pos).getValue(PaviseBlock.WEAR) == PaviseBlock.MAX_HITS - 1,
				"23 hits counted on the lower half, from hits on the upper");
		BlockState state = helper.getLevel().getBlockState(pos.above());
		state.onProjectileHit(helper.getLevel(), state, hit, arrow);
		check(helper.getLevel().getBlockState(pos).isAir() && helper.getLevel().getBlockState(pos.above()).isAir(),
				"the 24th hit breaks both halves");
		check(drops(helper, Pavise.ITEM).isEmpty(), "a worn-out pavise drops nothing");
		helper.succeed();
	}

	/** Broken before it's worn out (from the upper half), it drops itself, once. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void paviseDropsItself(GameTestHelper helper) {
		BlockPos pos = placePavise(helper);
		helper.getLevel().destroyBlock(pos.above(), true);
		check(helper.getLevel().getBlockState(pos).isAir(), "breaking the upper half takes the lower");
		check(count(drops(helper, Pavise.ITEM)) == 1, "one pavise dropped, was " + count(drops(helper, Pavise.ITEM)));
		helper.succeed();
	}

	// ---- Barricade ----

	/** Facing south, the placer's left is east (+X). */
	private static BlockPos side(BlockPos centre, BarricadeBlock.Part part) {
		return BarricadeBlock.partPos(centre, Direction.SOUTH, part);
	}

	private static BlockPos placeBarricade(GameTestHelper helper, boolean wall) {
		floor(helper);
		if (wall) {
			helper.setBlock(side(AT, BarricadeBlock.Part.LEFT), Blocks.STONE);
		}
		ServerPlayer player = player(helper, new BlockPos(4, 1, 1));
		placeOnFloor(helper, player, new ItemStack(Barricade.ITEM), AT);
		player.moveTo(Vec3.atCenterOf(helper.absolutePos(new BlockPos(0, 1, 0))));
		return helper.absolutePos(AT);
	}

	/** Three segments across the view, the centre where it was used. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void barricadeUnfoldsThreeWide(GameTestHelper helper) {
		placeBarricade(helper, false);
		for (BarricadeBlock.Part part : BarricadeBlock.Part.values()) {
			BlockState state = helper.getBlockState(side(AT, part));
			check(state.is(Barricade.BLOCK) && state.getValue(BarricadeBlock.PART) == part
					&& state.getValue(BarricadeBlock.FACING) == Direction.SOUTH, part + " segment, was " + state);
		}
		helper.succeed();
	}

	/** A side without room is left out. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void barricadeAtAWall(GameTestHelper helper) {
		placeBarricade(helper, true);
		check(helper.getBlockState(side(AT, BarricadeBlock.Part.LEFT)).is(Blocks.STONE), "the wall is still there");
		check(helper.getBlockState(AT).is(Barricade.BLOCK), "centre");
		check(helper.getBlockState(side(AT, BarricadeBlock.Part.RIGHT)).is(Barricade.BLOCK), "right");
		helper.succeed();
	}

	/** 1.5 blocks of collision for a zombie or a horse; none for an arrow. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void barricadeCollision(GameTestHelper helper) {
		BlockPos pos = placeBarricade(helper, false);
		BlockState state = helper.getLevel().getBlockState(pos);
		Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 7));
		Horse horse = helper.spawnWithNoFreeWill(EntityType.HORSE, new BlockPos(7, 1, 7));
		Arrow arrow = new Arrow(helper.getLevel(), 0, 0, 0);
		for (Entity entity : List.of(zombie, horse)) {
			double top = state.getCollisionShape(helper.getLevel(), pos, CollisionContext.of(entity)).max(Direction.Axis.Y);
			check(top == 1.5, entity.getType() + " collides 1.5 high, was " + top);
		}
		check(state.getCollisionShape(helper.getLevel(), pos, CollisionContext.of(arrow)).isEmpty(), "arrows pass");
		helper.succeed();
	}

	/** A zombie walking into it is stopped, and can't step up onto it. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void barricadeStopsWalkers(GameTestHelper helper) {
		BlockPos pos = placeBarricade(helper, false);
		Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 6));
		helper.runAtTickTime(5, () -> {
			for (int i = 0; i < 10; i++) {
				zombie.move(MoverType.SELF, new Vec3(0, 0, -0.3));
			}
			check(zombie.getZ() > pos.getZ() + 11 / 16.0, "the zombie stopped at the frame, z " + (zombie.getZ() - pos.getZ()));
			check(zombie.getY() < pos.getY() + 0.5, "on the ground");
			helper.succeed();
		});
	}

	/** An arrow flies through the frame. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void barricadeLetsArrowsThrough(GameTestHelper helper) {
		BlockPos pos = placeBarricade(helper, false);
		Arrow shot = arrow(helper, Vec3.atCenterOf(pos).add(0, 0, 2.5), new Vec3(0, 0, -1.5));
		helper.succeedWhen(() -> check(shot.getZ() < pos.getZ() - 2, "the arrow is through, z " + (shot.getZ() - pos.getZ())));
	}

	/** Mobs plan their way round it. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void barricadeMobsPathAround(GameTestHelper helper) {
		floor(helper);
		for (int x = 0; x <= 5; x++) {
			helper.setBlock(new BlockPos(x, 1, 4), Barricade.BLOCK.defaultBlockState()
					.setValue(BarricadeBlock.FACING, Direction.SOUTH).setValue(BarricadeBlock.PART, BarricadeBlock.Part.CENTRE));
		}
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 1, 1));
		helper.runAtTickTime(10, () -> {
			Path path = pig.getNavigation().createPath(helper.absolutePos(new BlockPos(2, 1, 7)), 0);
			check(path != null, "a path");
			StringBuilder nodes = new StringBuilder();
			for (int i = 0; i < path.getNodeCount(); i++) {
				nodes.append(path.getNode(i).asBlockPos().subtract(helper.absolutePos(BlockPos.ZERO)).toShortString()).append("; ");
			}
			// Past the line (the search may stop a step short of the goal).
			check(path.getEndNode().z - helper.absolutePos(BlockPos.ZERO).getZ() >= 5, "the pig gets past the line: " + nodes);
			boolean round = false;
			for (int i = 0; i < path.getNodeCount(); i++) {
				BlockPos node = path.getNode(i).asBlockPos();
				check(!helper.getLevel().getBlockState(node).is(Barricade.BLOCK), "the path goes through a barricade at " + node);
				// Round either end of the line (x 0 to 5); here the west side is open too.
				int x = node.getX() - helper.absolutePos(BlockPos.ZERO).getX();
				round |= x >= 6 || x < 0;
			}
			check(round, "it goes round the end: " + nodes);
			helper.succeed();
		});
	}

	/** Breaking a side folds the whole barricade back into one item. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void barricadeFolds(GameTestHelper helper) {
		BlockPos pos = placeBarricade(helper, false);
		helper.getLevel().destroyBlock(BarricadeBlock.partPos(pos, Direction.SOUTH, BarricadeBlock.Part.LEFT), true);
		for (BarricadeBlock.Part part : BarricadeBlock.Part.values()) {
			check(helper.getLevel().getBlockState(BarricadeBlock.partPos(pos, Direction.SOUTH, part)).isAir(), part + " gone");
		}
		check(count(drops(helper, Barricade.ITEM)) == 1, "one barricade dropped, was " + count(drops(helper, Barricade.ITEM)));
		helper.succeed();
	}

	// ---- Cheval de frise ----

	private static BlockPos placeCheval(GameTestHelper helper) {
		floor(helper);
		helper.setBlock(AT, ChevalDeFrise.BLOCK);
		return helper.absolutePos(AT);
	}

	/** A pig pushed against it takes 2 damage. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void chevalSpikesHurt(GameTestHelper helper) {
		BlockPos pos = placeCheval(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 1, 4));
		pig.moveTo(pos.getX() - 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
		helper.runAtTickTime(2, () -> {
			pig.move(MoverType.SELF, new Vec3(0.3, 0, 0));
			check(pig.getHealth() == pig.getMaxHealth() - ChevalDeFriseBlock.DAMAGE, "the pig took 2, health " + pig.getHealth());
			helper.succeed();
		});
	}

	/** Collision: 15/16 high for people and mobs, 2 blocks for a horse. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void chevalMountCollision(GameTestHelper helper) {
		BlockPos pos = placeCheval(helper);
		BlockState state = helper.getLevel().getBlockState(pos);
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 7));
		Horse horse = helper.spawnWithNoFreeWill(EntityType.HORSE, new BlockPos(7, 1, 7));
		check(state.getCollisionShape(helper.getLevel(), pos, CollisionContext.of(pig)).max(Direction.Axis.Y) == 15 / 16.0, "pig");
		check(state.getCollisionShape(helper.getLevel(), pos, CollisionContext.of(horse)).max(Direction.Axis.Y) == 2.0, "horse");
		helper.succeed();
	}

	/** In the air 1.6 above the floor, a horse moving at it is stopped; a pig at the same height goes over. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void chevalHorseCantJumpIt(GameTestHelper helper) {
		BlockPos pos = placeCheval(helper);
		Horse horse = helper.spawnWithNoFreeWill(EntityType.HORSE, new BlockPos(2, 1, 4));
		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 1, 6));
		helper.runAtTickTime(2, () -> {
			horse.setPos(pos.getX() - 1.0, pos.getY() + 1.6, pos.getZ() + 0.5);
			pig.setPos(pos.getX() - 1.0, pos.getY() + 1.6, pos.getZ() + 0.5);
			// In the air: no step-up.
			horse.setOnGround(false);
			pig.setOnGround(false);
			horse.move(MoverType.SELF, new Vec3(0.5, 0, 0));
			check(horse.getX() + horse.getBbWidth() / 2 <= pos.getX() + 1 / 16.0 + 1.0e-6,
					"the horse is stopped short, front at " + (horse.getX() + horse.getBbWidth() / 2 - pos.getX()));
			horse.discard();
			pig.move(MoverType.SELF, new Vec3(1.5, 0, 0));
			check(Math.abs(pig.getX() - (pos.getX() + 0.5)) < 1.0e-6, "control: a pig at that height passes over, x " + (pig.getX() - pos.getX()));
			helper.succeed();
		});
	}

	/** A horse won't take off within reach of one; out of reach, the same jump goes up. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void chevalHorseWontTakeOff(GameTestHelper helper) {
		BlockPos pos = placeCheval(helper);
		Horse near = helper.spawnWithNoFreeWill(EntityType.HORSE, new BlockPos(2, 1, 4));
		Horse far = helper.spawnWithNoFreeWill(EntityType.HORSE, new BlockPos(2, 1, 4));
		near.moveTo(pos.getX() - 1.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
		far.moveTo(pos.getX() - 3.5, pos.getY(), pos.getZ() - 3.5, 0, 0);
		helper.runAtTickTime(2, () -> {
			check(!jump(far), "control: out of reach, the horse jumps");
			check(jump(near), "next to a cheval de frise, the horse won't take off");
			helper.succeed();
		});
	}

	/**
	 * Runs a full-strength jump for a saddled horse with a zombie rider (a rider the server moves the horse for);
	 * whether it was refused (the horse didn't go up).
	 */
	private static boolean jump(Horse horse) {
		horse.equipSaddle(null);
		Zombie rider = EntityType.ZOMBIE.create(horse.level);
		rider.setNoAi(true);
		rider.moveTo(horse.getX(), horse.getY(), horse.getZ(), 0, 0);
		horse.level.addFreshEntity(rider);
		check(rider.startRiding(horse, true), "control: the zombie rides the horse");
		horse.setOnGround(true);
		horse.setDeltaMovement(Vec3.ZERO);
		try {
			Field pending = net.minecraft.world.entity.animal.horse.AbstractHorse.class.getDeclaredField("playerJumpPendingScale");
			pending.setAccessible(true);
			pending.setFloat(horse, 1.0f);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		horse.travel(Vec3.ZERO);
		rider.discard();
		return horse.getDeltaMovement().y <= 0;
	}

	/** A ridden horse running into it at speed takes 6 and throws its rider, who is stunned. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 40)
	public void chevalHorseBreaker(GameTestHelper helper) {
		BlockPos pos = placeCheval(helper);
		ServerPlayer rider = player(helper, new BlockPos(1, 1, 4));
		Horse horse = helper.spawnWithNoFreeWill(EntityType.HORSE, new BlockPos(1, 1, 4));
		double startX = pos.getX() - 3.0;
		horse.moveTo(startX, pos.getY(), pos.getZ() + 0.5, 0, 0);
		check(rider.startRiding(horse, true), "control: the player rides the horse");
		float health = horse.getHealth();
		// A gallop: 0.3 blocks a tick (6 blocks a second) for a few ticks, then into the stakes.
		for (int tick = 1; tick <= 6; tick++) {
			double x = startX + tick * 0.3;
			helper.runAtTickTime(tick, () -> horse.setPos(x, horse.getY(), horse.getZ()));
		}
		helper.runAtTickTime(7, () -> {
			horse.move(MoverType.SELF, new Vec3(0.6, 0, 0));
			check(horse.getHealth() == health - ChevalDeFriseBlock.CHARGE_DAMAGE, "the horse took 6, " + (health - horse.getHealth()));
			check(!rider.isPassenger(), "the rider is thrown");
			check(rider.hasEffect(ModEffects.STUN), "and stunned");
			helper.succeed();
		});
	}
}
