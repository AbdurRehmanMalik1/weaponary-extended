package net.firstwemine1.weaponry.test;

import java.lang.reflect.Field;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.ability.StilettoAbility;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponMaterial;
import net.firstwemine1.weaponry.item.WeaponType;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The stiletto: weaker than the dagger, and Catch Blade, its parry. A caught frontal melee hit is cancelled,
 * staggers the attacker, costs 1 durability, puts every stiletto on cooldown and opens the next hit to ignore armor.
 */
public class StilettoGameTest implements FabricGameTest {
	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new GameTestAssertException(message);
		}
	}

	private static ItemStack stiletto(WeaponMaterial material) {
		return new ItemStack(ModItems.get(WeaponType.STILETTO, material));
	}

	private static void floor(GameTestHelper helper) {
		for (int x = 0; x < 9; x++) {
			for (int z = 0; z < 9; z++) {
				helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
	}

	/** A survival player at the test's (4, 1, 4), facing +Z (world south), who can be hurt straight away. */
	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 1, 4)));
		player.moveTo(at.x, at.y, at.z, 0, 0);
		TestPlayers.noSpawnProtection(player);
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

	/** Puts {@code entity} {@code dz} blocks along world Z from the player (positive: in front of it). */
	private static <T extends LivingEntity> T place(T entity, ServerPlayer player, double dz) {
		entity.moveTo(player.getX(), player.getY(), player.getZ() + dz, 180, 0);
		return entity;
	}

	private static float attackDamage(ItemStack stack) {
		double total = 1.0;   // the player's own base damage
		for (ItemAttributeModifiers.Entry entry : stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()) {
			if (entry.attribute().is(Attributes.ATTACK_DAMAGE)) {
				total += entry.modifier().amount();
			}
		}
		return (float) total;
	}

	private static void raise(ServerPlayer player, InteractionHand hand) {
		player.getItemInHand(hand).use(player.level(), player, hand);
		check(player.isUsingItem(), "control: the stiletto is raised");
	}

	// ---- Stats ----

	/** Weaker than the dagger in every tier: an iron stiletto does 2, the iron dagger 4. Speed 2.0, sword durability. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void weakerThanTheDagger(GameTestHelper helper) {
		check(attackDamage(stiletto(WeaponMaterial.IRON)) == 2.0f, "an iron stiletto does 2 damage, was " + attackDamage(stiletto(WeaponMaterial.IRON)));
		for (WeaponMaterial material : WeaponType.STILETTO.materials()) {
			float stiletto = attackDamage(stiletto(material));
			float dagger = attackDamage(new ItemStack(ModItems.get(WeaponType.DAGGER, material)));
			check(stiletto < dagger, material.id() + " stiletto (" + stiletto + ") is weaker than the dagger (" + dagger + ")");
		}
		check(WeaponType.STILETTO.attackSpeed() == 2.0f, "attack speed 2.0");
		check(stiletto(WeaponMaterial.IRON).getMaxDamage() == Items.IRON_SWORD.getDefaultInstance().getMaxDamage(),
				"sword durability: " + stiletto(WeaponMaterial.IRON).getMaxDamage());
		check(stiletto(WeaponMaterial.IRON).getUseDuration(helper.makeMockServerPlayerInLevel()) == StilettoAbility.PARRY_TICKS,
				"the parry lasts 0.3 s (6 ticks)");
		helper.succeed();
	}

	/** Every crafted tier has its recipe: the blade, then the stick between two quillons. (Netherite is smithed.) */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void everyTierHasARecipe(GameTestHelper helper) {
		net.minecraft.world.item.Item a = net.minecraft.world.item.Items.AIR;
		net.minecraft.world.item.Item s = net.minecraft.world.item.Items.STICK;
		java.util.Map<String, net.minecraft.world.item.Item> materials = java.util.Map.of(
				"wooden", net.minecraft.world.item.Items.OAK_PLANKS, "stone", net.minecraft.world.item.Items.COBBLESTONE,
				"copper", net.minecraft.world.item.Items.COPPER_INGOT, "iron", net.minecraft.world.item.Items.IRON_INGOT,
				"golden", net.minecraft.world.item.Items.GOLD_INGOT, "diamond", net.minecraft.world.item.Items.DIAMOND);
		for (WeaponMaterial material : WeaponType.STILETTO.materials()) {
			net.minecraft.world.item.Item m = materials.get(material.id());
			if (m == null) {
				continue;
			}
			ItemStack made = TestCrafting.craft(helper, a, m, a, a, m, a, m, s, m);
			check(made.is(ModItems.get(WeaponType.STILETTO, material)), material.id() + " stiletto recipe, made " + made);
		}
		helper.succeed();
	}

	// ---- Catch Blade ----

	/** A frontal melee hit from a mob is caught: no damage, the mob is knocked back, 1 durability, all stilettos cool down. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void catchesAFrontalHit(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, stiletto(WeaponMaterial.IRON));
		Pig pig = place(helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 1, 4)), player, 1.5);
		raise(player, InteractionHand.MAIN_HAND);
		boolean hurt = player.hurtServer(helper.getLevel(), player.damageSources().mobAttack(pig), 4.0f);
		check(!hurt && player.getHealth() == player.getMaxHealth(), "the caught hit does no damage");
		check(!player.isUsingItem(), "the catch ends the parry");
		check(player.getMainHandItem().getDamageValue() == 1, "a catch costs 1 durability");
		check(pig.getDeltaMovement().z > 0, "the mob is knocked back, away from the player");
		for (Item item : ModItems.variants(WeaponType.STILETTO)) {
			check(player.getCooldowns().isOnCooldown(item.getDefaultInstance()), "every stiletto cools down after a catch: " + item);
		}
		check(StilettoAbility.hasOpening(player), "the catch opens the next hit");
		helper.succeed();
	}

	/** A hit from behind isn't caught. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void notFromBehind(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, stiletto(WeaponMaterial.IRON));
		Pig pig = place(helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 1, 4)), player, -1.5);
		raise(player, InteractionHand.MAIN_HAND);
		check(player.hurtServer(helper.getLevel(), player.damageSources().mobAttack(pig), 4.0f), "a hit from behind lands");
		check(player.getHealth() < player.getMaxHealth(), "and does damage");
		check(!StilettoAbility.hasOpening(player), "no opening");
		helper.succeed();
	}

	/** Control: without the parry raised, the same frontal hit lands. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void notWithoutTheParry(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, stiletto(WeaponMaterial.IRON));
		Pig pig = place(helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 1, 4)), player, 1.5);
		check(player.hurtServer(helper.getLevel(), player.damageSources().mobAttack(pig), 4.0f), "control: with the stiletto lowered the hit lands");
		helper.succeed();
	}

	/** Arrows aren't caught: it parries melee only. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void meleeOnly(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, stiletto(WeaponMaterial.IRON));
		Pig pig = place(helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 1, 4)), player, 1.5);
		raise(player, InteractionHand.MAIN_HAND);
		net.minecraft.world.entity.projectile.Arrow arrow = new net.minecraft.world.entity.projectile.Arrow(
				helper.getLevel(), pig.getX(), pig.getY() + 1, pig.getZ(), new ItemStack(Items.ARROW), null);
		check(player.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, pig), 3.0f), "an arrow isn't parried");
		helper.succeed();
	}

	/** A player who swings into the catch gets Stagger for 1 s. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void staggersAPlayer(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, stiletto(WeaponMaterial.IRON));
		// The test server has PvP off, which stops player hits before any parry is reached.
		helper.getLevel().getServer().setPvpAllowed(true);
		ServerPlayer attacker = place(player(helper), player, 1.5);
		raise(player, InteractionHand.MAIN_HAND);
		check(!player.hurtServer(helper.getLevel(), player.damageSources().playerAttack(attacker), 4.0f), "the player's hit is caught");
		check(attacker.hasEffect(ModEffects.STAGGER), "the attacker is staggered");
		check(attacker.getEffect(ModEffects.STAGGER).getDuration() == StilettoAbility.STAGGER_TICKS, "for 1 s");
		helper.succeed();
	}

	/** It works from the off hand too, next to an empty main hand. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void worksFromTheOffHand(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.OFF_HAND, stiletto(WeaponMaterial.IRON));
		Pig pig = place(helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 1, 4)), player, 1.5);
		raise(player, InteractionHand.OFF_HAND);
		check(!player.hurtServer(helper.getLevel(), player.damageSources().mobAttack(pig), 4.0f), "the off-hand stiletto catches the hit");
		check(player.getOffhandItem().getDamageValue() == 1, "the off-hand stiletto took the durability");
		helper.succeed();
	}

	// ---- The opening ----

	/**
	 * After a catch, the next melee hit (here with an iron sword in the main hand) ignores all armor: against two
	 * villagers in full netherite, the one hit after the catch loses the sword's full 6, the control loses less.
	 * The opening is then used up.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void nextHitIgnoresArmor(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.OFF_HAND, stiletto(WeaponMaterial.IRON));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
		// Test players don't tick, which is what applies a held item's attributes: give the sword's 6 directly.
		player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(6.0);
		Villager opened = place(armored(helper), player, 1.5);
		Villager control = place(armored(helper), player, -1.5);
		// Worn armor only counts once the villagers have ticked.
		helper.runAfterDelay(5, () -> {
		check(control.getArmorValue() == 20, "control: the netherite counts, armor " + control.getArmorValue());

		// Control first: a full-charge sword hit on netherite, no opening.
		set(LivingEntity.class, player, "attackStrengthTicker", 100);
		player.attack(control);
		float controlLoss = control.getMaxHealth() - control.getHealth();

		Pig pig = place(helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 1, 4)), player, 1.0);
		raise(player, InteractionHand.OFF_HAND);
		check(!player.hurtServer(helper.getLevel(), player.damageSources().mobAttack(pig), 4.0f), "control: the catch happened");
		pig.discard();
		set(LivingEntity.class, player, "attackStrengthTicker", 100);
		player.attack(opened);
		float openedLoss = opened.getMaxHealth() - opened.getHealth();

		check(controlLoss > 0 && controlLoss < 6.0f - 0.5f, "control: netherite soaks up part of the sword's 6, lost " + controlLoss);
		check(Math.abs(openedLoss - 6.0f) < 0.01f, "after a catch the sword's full 6 gets through, lost " + openedLoss);
		check(!StilettoAbility.hasOpening(player), "the opening is used up by the hit");
		helper.succeed();
		});
	}

	/** The opening lasts 2 s: unused, it's gone after that. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void openingLastsTwoSeconds(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, stiletto(WeaponMaterial.IRON));
		Pig pig = place(helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 1, 4)), player, 1.5);
		raise(player, InteractionHand.MAIN_HAND);
		check(!player.hurtServer(helper.getLevel(), player.damageSources().mobAttack(pig), 4.0f), "control: the catch happened");
		helper.runAfterDelay(StilettoAbility.OPENING - 5, () -> check(StilettoAbility.hasOpening(player), "still open just before 2 s"));
		helper.runAfterDelay(StilettoAbility.OPENING + 2, () -> {
			check(!StilettoAbility.hasOpening(player), "gone after 2 s");
			helper.succeed();
		});
	}

	private static Villager armored(GameTestHelper helper) {
		Villager villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(4, 1, 4));
		villager.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
		villager.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
		villager.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
		villager.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
		return villager;
	}
}
