package net.firstwemine1.weaponry.e2e;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.ability.RapierAbility;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.firstwemine1.weaponry.enchantment.ModEnchantments;
import net.firstwemine1.weaponry.enchantment.WeaponEnchantment;
import net.firstwemine1.weaponry.entity.RopeDart;
import net.firstwemine1.weaponry.entity.ThrownWeapon;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.firstwemine1.weaponry.item.WeaponMaterial;
import net.firstwemine1.weaponry.item.WeaponType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.potion.Effect;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.item.ArmorStandEntity;
import net.minecraft.entity.monster.ZombieEntity;
import net.minecraft.inventory.container.RepairContainer;
import net.minecraft.item.EnchantedBookItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.world.GameType;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.EntityRayTraceResult;

/**
 * Who takes the mod's enchantments and what they do, with real attacks by the real player of a client check. Run by
 * {@link RopeDartClientE2E}, which throws the rope dart itself.
 */
final class EnchantmentChecks {
	private static final List<Enchantment> MELEE = Arrays.asList(ModEnchantments.SERRATION, ModEnchantments.VENOM,
			ModEnchantments.CHILL, ModEnchantments.CONCUSSION, ModEnchantments.EXECUTIONER, ModEnchantments.SIPHON, ModEnchantments.RUSH);
	private static final List<Enchantment> ROPE = Arrays.asList(ModEnchantments.LONGLINE, ModEnchantments.QUICK_REEL);

	private final ServerPlayerEntity player;
	private final ServerWorld level;
	private final BlockPos origin;
	private final Consumer<String> failures;

	private EnchantmentChecks(ServerPlayerEntity player, BlockPos origin, Consumer<String> failures) {
		this.player = player;
		this.level = (ServerWorld) player.level;
		this.origin = origin;
		this.failures = failures;
	}

	/** Runs every check on the server thread; each failure is added to {@code failures}. */
	static void runAll(ServerPlayerEntity player, BlockPos origin, Consumer<String> failures) {
		EnchantmentChecks checks = new EnchantmentChecks(player, origin, failures);
		checks.run("enchanting table", checks::enchantingTable);
		checks.run("anvil", checks::anvilRules);
		checks.run("serration", () -> checks.onHit(ModEnchantments.SERRATION, ModEffects.BLEED.get(), 80));
		checks.run("venom", () -> checks.onHit(ModEnchantments.VENOM, Effects.POISON, 100));
		checks.run("chill", () -> checks.onHit(ModEnchantments.CHILL, Effects.MOVEMENT_SLOWDOWN, 40));
		checks.run("concussion", () -> checks.onHit(ModEnchantments.CONCUSSION, ModEffects.DAZE.get(), 40));
		checks.run("off hand", checks::offHand);
		checks.run("one stack of Bleed", checks::serrationStopsAtOneStack);
		checks.run("executioner", checks::executioner);
		checks.run("mobs", checks::mobs);
		checks.run("thrown weapons and Thrust", checks::outsideAttack);
		checks.run("siphon", checks::siphon);
		checks.run("rush", checks::rush);
		checks.run("rope numbers", checks::ropeNumbers);
		Weaponry.LOGGER.info("ENCHANTMENT CHECKS DONE: 14");
	}

	private void run(String name, Runnable check) {
		try {
			hold(ItemStack.EMPTY);
			player.setHealth(player.getMaxHealth());
			check.run();
		} catch (RuntimeException e) {
			Weaponry.LOGGER.error("Enchantment check {} failed", name, e);
			failures.accept(name + ": " + e.getMessage());
		} finally {
			for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AxisAlignedBB(origin).inflate(12), entity -> entity != player)) {
				entity.remove();
			}
			player.removeAllEffects();
			hold(ItemStack.EMPTY);
		}
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new IllegalStateException(message);
		}
	}

	private static void near(double actual, double expected, double margin, String what) {
		check(Math.abs(actual - expected) <= margin, what + ": expected " + expected + " (+-" + margin + "), got " + actual);
	}

	private static String name(Enchantment enchantment) {
		return enchantment.getDescriptionId();
	}

	private static ItemStack enchanted(Item item, Enchantment enchantment, int level) {
		ItemStack stack = new ItemStack(item);
		if (level > 0) {
			stack.enchant(enchantment, level);
		}
		return stack;
	}

	private static Item weapon(WeaponType type) {
		return ModItems.get(type, WeaponMaterial.IRON);
	}

	private void hold(ItemStack stack) {
		player.inventory.clearContent();
		player.setItemInHand(Hand.MAIN_HAND, stack);
	}

	private <T extends LivingEntity> T still(EntityType<T> type) {
		T entity = type.create(level);
		entity.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, 0, 0);
		if (entity instanceof MobEntity) {
			((MobEntity) entity).setNoAi(true);
		}
		level.addFreshEntity(entity);
		return entity;
	}

	/** A pig with 100 health, so hits don't kill it. */
	private PigEntity bigPig() {
		PigEntity pig = still(EntityType.PIG);
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
		pig.setHealth(100);
		return pig;
	}

	private void charge(boolean full) {
		try {
			Field field = LivingEntity.class.getDeclaredField("attackStrengthTicker");
			field.setAccessible(true);
			field.setInt(player, full ? 100 : 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private void attack(LivingEntity target, boolean full) {
		player.getMainHandItem().setDamageValue(0);
		charge(full);
		player.attack(target);
	}

	/** The share of {@code hits} hits that left {@code effect} on the target, which is healed in between. */
	private static double share(LivingEntity target, Effect effect, int hits, Runnable hit) {
		int procs = 0;
		for (int i = 0; i < hits; i++) {
			target.setHealth(target.getMaxHealth());
			target.invulnerableTime = 0;
			target.removeAllEffects();
			hit.run();
			if (target.hasEffect(effect)) {
				procs++;
			}
		}
		return procs / (double) hits;
	}

	/** Damage of one hit on a target with {@code health} left. */
	private static double damage(LivingEntity target, float health, Runnable hit) {
		target.setHealth(health);
		target.invulnerableTime = 0;
		hit.run();
		return health - target.getHealth();
	}

	/** What a hit does more to a target just below half of its 100 health than to one at half. */
	private static double executed(LivingEntity target, Runnable hit) {
		return damage(target, 49.5f, hit) - damage(target, 50, hit);
	}

	// ---- Who takes them ----

	private static Set<Enchantment> offered(Item item) {
		Set<Enchantment> offered = new HashSet<>();
		for (int cost = 1; cost <= 50; cost++) {
			for (EnchantmentData instance : EnchantmentHelper.getAvailableEnchantmentResults(cost, new ItemStack(item), false)) {
				offered.add(instance.enchantment);
			}
		}
		return offered;
	}

	private void enchantingTable() {
		for (Item item : Arrays.asList(Items.IRON_SWORD, Items.IRON_AXE, Items.BOW, Items.TRIDENT, Items.IRON_CHESTPLATE, Items.IRON_PICKAXE)) {
			check(offered(item).stream().noneMatch(enchantment -> enchantment instanceof WeaponEnchantment), "the table offers vanilla's " + item + " nothing new");
		}
		check(offered(Items.IRON_SWORD).contains(Enchantments.SWEEPING_EDGE), "vanilla's sword still takes Sweeping Edge");
		for (WeaponItem item : ModItems.all()) {
			Set<Enchantment> offered = offered(item);
			check(offered.containsAll(MELEE), item + " is offered every melee enchantment");
			for (Enchantment rope : ROPE) {
				check(offered.contains(rope) == (item.type() == WeaponType.ROPE_DART), item + ": rope enchantments only on the rope dart");
			}
			check(offered.contains(Enchantments.SHARPNESS), item + " still takes Sharpness");
			check(offered.contains(Enchantments.SWEEPING_EDGE) == item.type().sweeps(), item + ": Sweeping Edge only if it sweeps");
			check(Enchantments.SWEEPING_EDGE.canEnchant(new ItemStack(item)) == item.type().sweeps(), item + ": the same at the anvil");
		}
		check(offered(Items.BOOK).containsAll(MELEE) && offered(Items.BOOK).containsAll(ROPE), "books get all of them");
		for (Enchantment enchantment : MELEE) {
			check(!enchantment.isTradeable(), name(enchantment) + " isn't sold by librarians");
			check(enchantment.isDiscoverable() && !enchantment.isTreasureOnly(), name(enchantment) + " is found in loot");
		}
	}

	/** What an anvil makes of {@code base} and a book, empty if it refuses. */
	private ItemStack anvil(ItemStack base, Enchantment enchantment, int level) {
		player.experienceLevel = 100;
		RepairContainer menu = new RepairContainer(0, player.inventory);
		menu.getSlot(0).set(base);
		menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentData(enchantment, level)));
		menu.createResult();
		return menu.getSlot(2).getItem();
	}

	private void anvilTakes(ItemStack base, Enchantment enchantment, boolean takes) {
		ItemStack result = anvil(base.copy(), enchantment, 1);
		check((ModEnchantments.level(result, enchantment) == 1) == takes,
				"anvil: " + base + " " + EnchantmentHelper.getEnchantments(base).keySet() + (takes ? " takes " : " refuses ") + name(enchantment));
	}

	private void anvilRules() {
		player.setGameMode(GameType.SURVIVAL);
		for (Enchantment enchantment : MELEE) {
			anvilTakes(new ItemStack(Items.IRON_SWORD), enchantment, true);
			anvilTakes(new ItemStack(Items.IRON_AXE), enchantment, true);
			anvilTakes(new ItemStack(weapon(WeaponType.DAGGER)), enchantment, true);
			anvilTakes(new ItemStack(Items.BOW), enchantment, false);
			anvilTakes(new ItemStack(Items.IRON_CHESTPLATE), enchantment, false);
		}
		for (Enchantment enchantment : ROPE) {
			anvilTakes(new ItemStack(weapon(WeaponType.ROPE_DART)), enchantment, true);
			anvilTakes(new ItemStack(weapon(WeaponType.DAGGER)), enchantment, false);
			anvilTakes(new ItemStack(Items.IRON_SWORD), enchantment, false);
		}
		Item sword = Items.IRON_SWORD;
		anvilTakes(enchanted(sword, ModEnchantments.CHILL, 1), ModEnchantments.CONCUSSION, false);
		anvilTakes(enchanted(sword, ModEnchantments.CONCUSSION, 1), ModEnchantments.CHILL, false);
		anvilTakes(enchanted(sword, ModEnchantments.SIPHON, 1), ModEnchantments.RUSH, false);
		anvilTakes(enchanted(sword, Enchantments.SHARPNESS, 1), ModEnchantments.EXECUTIONER, false);
		anvilTakes(enchanted(sword, ModEnchantments.EXECUTIONER, 1), Enchantments.SMITE, false);
		// Mixing: these all go together.
		ItemStack mix = new ItemStack(sword);
		for (Enchantment enchantment : Arrays.asList(ModEnchantments.SERRATION, ModEnchantments.VENOM, ModEnchantments.CHILL, ModEnchantments.SIPHON, Enchantments.FIRE_ASPECT)) {
			anvilTakes(mix, enchantment, true);
			mix.enchant(enchantment, 1);
		}
		anvilTakes(enchanted(weapon(WeaponType.ROPE_DART), ModEnchantments.LONGLINE, 3), ModEnchantments.QUICK_REEL, true);
		// Vanilla's level cap: III + III stays III.
		ItemStack capped = anvil(enchanted(sword, ModEnchantments.VENOM, 3), ModEnchantments.VENOM, 3);
		check(ModEnchantments.level(capped, ModEnchantments.VENOM) <= 3, "the anvil doesn't go past level III");
	}

	// ---- Effects on hit, on a vanilla sword (another mod's weapon goes through the same attack) ----

	/** 45% at level III also shows that a hit rolls once: twice would be 70%. */
	private void onHit(Enchantment enchantment, Effect effect, int ticks) {
		PigEntity pig = bigPig();
		hold(enchanted(Items.WOODEN_SWORD, enchantment, 3));
		near(share(pig, effect, 1000, () -> attack(pig, true)), 0.45, 0.07, name(enchantment) + " III");
		near(share(pig, effect, 200, () -> attack(pig, false)), 0, 0, name(enchantment) + " on a weak hit");
		hold(enchanted(Items.WOODEN_SWORD, enchantment, 1));
		near(share(pig, effect, 1000, () -> attack(pig, true)), 0.15, 0.05, name(enchantment) + " I");
		hold(enchanted(Items.WOODEN_SWORD, enchantment, 3));
		for (int i = 0; i < 200 && share(pig, effect, 1, () -> attack(pig, true)) == 0; i++) {
		}
		EffectInstance instance = pig.getEffect(effect);
		check(instance != null && instance.getDuration() == ticks && instance.getAmplifier() == 0,
				name(enchantment) + " lasts " + ticks + " ticks at level I of the effect, got " + instance);
	}

	private void offHand() {
		PigEntity pig = bigPig();
		hold(new ItemStack(Items.WOODEN_SWORD));
		player.setItemInHand(Hand.OFF_HAND, enchanted(Items.WOODEN_SWORD, ModEnchantments.VENOM, 3));
		near(share(pig, Effects.POISON, 200, () -> attack(pig, true)), 0, 0, "Venom in the off hand");
	}

	private int bleedAfter(LivingEntity target, int hits) {
		target.removeAllEffects();
		for (int i = 0; i < hits; i++) {
			target.setHealth(target.getMaxHealth());
			target.invulnerableTime = 0;
			attack(target, true);
		}
		EffectInstance bleed = target.getEffect(ModEffects.BLEED.get());
		return bleed == null ? 0 : bleed.getAmplifier() + 1;
	}

	private void serrationStopsAtOneStack() {
		PigEntity pig = bigPig();
		hold(enchanted(Items.WOODEN_SWORD, ModEnchantments.SERRATION, 3));
		check(bleedAfter(pig, 100) == 1, "a sword with Serration never gets past one stack");
		hold(enchanted(weapon(WeaponType.MORNING_STAR), ModEnchantments.SERRATION, 3));
		check(bleedAfter(pig, 100) == 3, "a morning star with it still reaches three");
		ZombieEntity zombie = still(EntityType.ZOMBIE);
		hold(enchanted(Items.WOODEN_SWORD, ModEnchantments.SERRATION, 3));
		check(bleedAfter(zombie, 100) == 0, "undead don't bleed");
	}

	// ---- Executioner, mobs, hits outside PlayerEntity.attack ----

	private void executioner() {
		PigEntity pig = bigPig();
		for (int level = 0; level <= 5; level++) {
			hold(enchanted(Items.WOODEN_SWORD, ModEnchantments.EXECUTIONER, level));
			near(executed(pig, () -> attack(pig, true)), 1.25 * level, 0.001, "Executioner " + level);
		}
	}

	private void mobs() {
		PigEntity pig = bigPig();
		ZombieEntity zombie = still(EntityType.ZOMBIE);
		zombie.setItemInHand(Hand.MAIN_HAND, enchanted(Items.WOODEN_SWORD, ModEnchantments.EXECUTIONER, 4));
		near(executed(pig, () -> zombie.doHurtTarget(pig)), 5, 0.001, "a zombie's Executioner IV");
		zombie.setItemInHand(Hand.MAIN_HAND, enchanted(Items.WOODEN_SWORD, ModEnchantments.VENOM, 3));
		near(share(pig, Effects.POISON, 1000, () -> zombie.doHurtTarget(pig)), 0.45, 0.07, "a zombie's Venom III");
	}

	private static void call(Class<?> type, Object on, String method, Object... args) {
		for (Method candidate : type.getDeclaredMethods()) {
			if (candidate.getName().equals(method) && !candidate.isSynthetic()) {
				try {
					candidate.setAccessible(true);
					candidate.invoke(on, args);
					return;
				} catch (InvocationTargetException e) {
					throw new IllegalStateException(method + " threw " + e.getCause(), e.getCause());
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
			}
		}
		throw new IllegalStateException("no " + method + " in " + type);
	}

	/** Each of these comes right after a weak attack, whose charge must not count for them. */
	private void outsideAttack() {
		PigEntity pig = bigPig();
		PigEntity other = bigPig();
		for (Enchantment enchantment : Arrays.asList(ModEnchantments.VENOM, ModEnchantments.EXECUTIONER)) {
			ItemStack dart = enchanted(weapon(WeaponType.ROPE_DART), enchantment, 3);
			ItemStack spear = enchanted(weapon(WeaponType.SPEAR), enchantment, 3);
			ItemStack rapier = enchanted(weapon(WeaponType.RAPIER), enchantment, 3);
			hits(enchantment, "rope dart", pig, other, () -> call(RopeDart.class, new RopeDart(level, player, dart, 1), "onHitEntity", new EntityRayTraceResult(pig)));
			hits(enchantment, "thrown spear", pig, other, () -> call(ThrownWeapon.class, new ThrownWeapon(level, player, spear, 1), "onHitEntity", new EntityRayTraceResult(pig)));
			hold(rapier);
			hits(enchantment, "Thrust", pig, other, () -> call(RapierAbility.class, null, "thrust", level, player, pig, rapier, (WeaponItem) rapier.getItem()));
		}
	}

	private void hits(Enchantment enchantment, String what, PigEntity pig, PigEntity other, Runnable hit) {
		Runnable afterWeakAttack = () -> {
			attack(other, false);
			hit.run();
		};
		if (enchantment == ModEnchantments.VENOM) {
			near(share(pig, Effects.POISON, 1000, afterWeakAttack), 0.45, 0.07, "Venom III, " + what);
		} else {
			near(executed(pig, afterWeakAttack), 3.75, 0.001, "Executioner III, " + what);
		}
	}

	// ---- Kills ----

	private void kill(LivingEntity target) {
		target.setHealth(0.5f);
		target.invulnerableTime = 0;
		attack(target, true);
	}

	private void siphon() {
		hold(enchanted(Items.IRON_SWORD, ModEnchantments.SIPHON, 3));
		player.setHealth(10);
		PigEntity pig = bigPig();
		attack(pig, true);
		near(player.getHealth(), 10, 0, "a hit that doesn't kill heals nothing");
		kill(pig);
		check(!pig.isAlive(), "the pig died");
		near(player.getHealth(), 13, 0, "a kill heals 3");
		// A body that is still falling over.
		pig.deathTime = 5;
		ModEnchantments.afterHit(player.getMainHandItem(), player, pig);
		near(player.getHealth(), 13, 0, "a body heals nothing");
		ArmorStandEntity stand = still(EntityType.ARMOR_STAND);
		attack(stand, true);
		attack(stand, true);
		near(player.getHealth(), 13, 0, "an armor stand heals nothing");
	}

	private void rush() {
		for (int level = 1; level <= 3; level++) {
			player.removeAllEffects();
			hold(enchanted(Items.IRON_SWORD, ModEnchantments.RUSH, level));
			kill(still(EntityType.PIG));
			EffectInstance speed = player.getEffect(Effects.MOVEMENT_SPEED);
			check(speed != null && speed.getDuration() == 40 * level && speed.getAmplifier() == 0, "Rush " + level + ": Speed I for " + 2 * level + " s, got " + speed);
		}
	}

	// ---- Rope dart ----

	private void ropeNumbers() {
		for (int level = 0; level <= 3; level++) {
			RopeDart dart = new RopeDart(this.level, player, enchanted(weapon(WeaponType.ROPE_DART), ModEnchantments.QUICK_REEL, level), 1);
			near(dart.dragSpeed(), 0.35 + 0.1 * level, 1.0e-6, "drag speed at " + level);
			near(dart.climbSpeed(), 0.15 + 0.05 * level, 1.0e-6, "climb speed at " + level);
			near(RopeDart.ropeLength(enchanted(weapon(WeaponType.ROPE_DART), ModEnchantments.LONGLINE, level)), 12 + 4 * level, 0, "rope at " + level);
		}
		near(RopeDart.ropeLength(enchanted(weapon(WeaponType.ROPE_DART), ModEnchantments.LONGLINE, 100)), 24, 0, "a command-made level 100 counts as III");
	}
}
