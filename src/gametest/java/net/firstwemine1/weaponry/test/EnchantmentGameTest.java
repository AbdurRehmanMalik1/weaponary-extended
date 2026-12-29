package net.firstwemine1.weaponry.test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.firstwemine1.weaponry.enchantment.ModEnchantments;
import net.firstwemine1.weaponry.entity.RopeDart;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.firstwemine1.weaponry.item.WeaponMaterial;
import net.firstwemine1.weaponry.item.WeaponType;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The mod's enchantments: who takes them, what they do on any weapon, and the rope dart's Longline and Quick Reel. */
public class EnchantmentGameTest implements FabricGameTest {
	private static final BlockPos AT = new BlockPos(4, 1, 4);
	private static final List<ResourceKey<Enchantment>> MELEE = List.of(ModEnchantments.SERRATION, ModEnchantments.VENOM,
			ModEnchantments.CHILL, ModEnchantments.CONCUSSION, ModEnchantments.EXECUTIONER, ModEnchantments.SIPHON, ModEnchantments.RUSH);
	private static final List<ResourceKey<Enchantment>> ROPE = List.of(ModEnchantments.LONGLINE, ModEnchantments.QUICK_REEL);

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new GameTestAssertException(message);
		}
	}

	private static void near(double actual, double expected, double margin, String what) {
		check(Math.abs(actual - expected) <= margin, what + ": expected " + expected + " (+-" + margin + "), got " + actual);
	}

	private static Holder<Enchantment> holder(GameTestHelper helper, ResourceKey<Enchantment> key) {
		return helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
	}

	private static ItemStack enchanted(GameTestHelper helper, Item item, ResourceKey<Enchantment> key, int level) {
		ItemStack stack = new ItemStack(item);
		if (level > 0) {
			stack.enchant(holder(helper, key), level);
		}
		return stack;
	}

	private static Item weapon(WeaponType type) {
		return ModItems.get(type, WeaponMaterial.IRON);
	}

	private static ServerPlayer player(GameTestHelper helper, Vec3 pos, ItemStack held) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		player.moveTo(pos.x, pos.y, pos.z, 0, 0);
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		return player;
	}

	private static ServerPlayer player(GameTestHelper helper, ItemStack held) {
		return player(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 1, 2))), held);
	}

	private static <T extends LivingEntity> T still(GameTestHelper helper, EntityType<T> type) {
		T entity = helper.spawn(type, AT);
		if (entity instanceof net.minecraft.world.entity.Mob mob) {
			mob.setNoAi(true);
		}
		return entity;
	}

	private static void charge(LivingEntity player, int ticks) {
		try {
			Field field = LivingEntity.class.getDeclaredField("attackStrengthTicker");
			field.setAccessible(true);
			field.setInt(player, ticks);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Real attacks on a pig that is healed in between; how many of them left {@code effect} on it. */
	private static int procs(ServerPlayer player, LivingEntity target, Holder<MobEffect> effect, int hits, boolean fullCharge) {
		int procs = 0;
		for (int i = 0; i < hits; i++) {
			target.setHealth(target.getMaxHealth());
			target.invulnerableTime = 0;
			target.removeAllEffects();
			player.getMainHandItem().setDamageValue(0);
			charge(player, fullCharge ? 100 : 0);
			player.attack(target);
			if (target.hasEffect(effect)) {
				procs++;
			}
		}
		return procs;
	}

	// ---- Who takes them ----

	private static Set<ResourceKey<Enchantment>> offered(GameTestHelper helper, Item item) {
		var table = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getTag(EnchantmentTags.IN_ENCHANTING_TABLE).orElseThrow();
		Set<ResourceKey<Enchantment>> keys = new java.util.HashSet<>();
		for (int cost = 1; cost <= 50; cost++) {
			for (EnchantmentInstance instance : EnchantmentHelper.getAvailableEnchantmentResults(cost, new ItemStack(item), table.stream())) {
				keys.add(instance.enchantment.unwrapKey().orElseThrow());
			}
		}
		return keys;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void enchantingTable(GameTestHelper helper) {
		for (Item item : List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.MACE, Items.BOW, Items.TRIDENT, Items.IRON_CHESTPLATE, Items.IRON_PICKAXE)) {
			Set<String> ours = offered(helper, item).stream().map(key -> key.location().getNamespace()).filter(Weaponry.MOD_ID::equals).collect(Collectors.toSet());
			check(ours.isEmpty(), "the table offers vanilla's " + item + " nothing new");
		}
		for (WeaponItem item : ModItems.all()) {
			Set<ResourceKey<Enchantment>> keys = offered(helper, item);
			check(keys.containsAll(MELEE), item + " is offered every melee enchantment");
			check(keys.containsAll(ROPE) == (item.type() == WeaponType.ROPE_DART), item + ": rope enchantments only on the rope dart");
			check(keys.contains(Enchantments.SHARPNESS), item + " still takes Sharpness");
			check(keys.contains(Enchantments.SWEEPING_EDGE) == item.type().sweeps(), item + ": Sweeping Edge only if it sweeps");
		}
		check(offered(helper, Items.BOOK).containsAll(MELEE) && offered(helper, Items.BOOK).containsAll(ROPE), "books get all of them");
		for (ResourceKey<Enchantment> key : MELEE) {
			check(!holder(helper, key).is(EnchantmentTags.TRADEABLE), key.location() + " isn't sold by librarians");
			check(holder(helper, key).is(EnchantmentTags.ON_RANDOM_LOOT), key.location() + " is found in loot");
		}
		helper.succeed();
	}

	/** What an anvil makes of {@code base} and a book, empty if it refuses. */
	private static ItemStack anvil(GameTestHelper helper, ItemStack base, ResourceKey<Enchantment> key, int level) {
		ServerPlayer player = player(helper, ItemStack.EMPTY);
		player.giveExperienceLevels(100);
		AnvilMenu menu = new AnvilMenu(0, player.getInventory());
		menu.getSlot(0).set(base);
		menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder(helper, key), level)));
		menu.createResult();
		return menu.getSlot(2).getItem();
	}

	private static void anvilTakes(GameTestHelper helper, ItemStack base, ResourceKey<Enchantment> key, boolean takes) {
		ItemStack result = anvil(helper, base.copy(), key, 1);
		check((ModEnchantments.level(result, key) == 1) == takes, "anvil: " + base + " " + base.getEnchantments() + (takes ? " takes " : " refuses ") + key.location());
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anvilRules(GameTestHelper helper) {
		for (ResourceKey<Enchantment> key : MELEE) {
			anvilTakes(helper, new ItemStack(Items.IRON_SWORD), key, true);
			anvilTakes(helper, new ItemStack(Items.IRON_AXE), key, true);
			anvilTakes(helper, new ItemStack(Items.MACE), key, true);
			anvilTakes(helper, new ItemStack(weapon(WeaponType.DAGGER)), key, true);
			anvilTakes(helper, new ItemStack(Items.BOW), key, false);
			anvilTakes(helper, new ItemStack(Items.IRON_CHESTPLATE), key, false);
		}
		for (ResourceKey<Enchantment> key : ROPE) {
			anvilTakes(helper, new ItemStack(weapon(WeaponType.ROPE_DART)), key, true);
			anvilTakes(helper, new ItemStack(weapon(WeaponType.DAGGER)), key, false);
			anvilTakes(helper, new ItemStack(Items.IRON_SWORD), key, false);
		}
		Item sword = Items.IRON_SWORD;
		anvilTakes(helper, enchanted(helper, sword, ModEnchantments.CHILL, 1), ModEnchantments.CONCUSSION, false);
		anvilTakes(helper, enchanted(helper, sword, ModEnchantments.CONCUSSION, 1), ModEnchantments.CHILL, false);
		anvilTakes(helper, enchanted(helper, sword, ModEnchantments.SIPHON, 1), ModEnchantments.RUSH, false);
		anvilTakes(helper, enchanted(helper, sword, Enchantments.SHARPNESS, 1), ModEnchantments.EXECUTIONER, false);
		anvilTakes(helper, enchanted(helper, sword, ModEnchantments.EXECUTIONER, 1), Enchantments.SMITE, false);
		// Mixing: these all go together.
		ItemStack mix = new ItemStack(sword);
		for (ResourceKey<Enchantment> key : List.of(ModEnchantments.SERRATION, ModEnchantments.VENOM, ModEnchantments.CHILL, ModEnchantments.SIPHON, Enchantments.FIRE_ASPECT)) {
			anvilTakes(helper, mix, key, true);
			mix.enchant(holder(helper, key), 1);
		}
		anvilTakes(helper, enchanted(helper, weapon(WeaponType.ROPE_DART), ModEnchantments.LONGLINE, 3), ModEnchantments.QUICK_REEL, true);
		// Vanilla's level cap: III + III stays III.
		ItemStack capped = anvil(helper, enchanted(helper, sword, ModEnchantments.VENOM, 3), ModEnchantments.VENOM, 3);
		check(ModEnchantments.level(capped, ModEnchantments.VENOM) <= 3, "the anvil doesn't go past level III");
		helper.succeed();
	}

	// ---- Effects on hit, on a vanilla sword (another mod's weapon goes through the same attack) ----

	private static void onHit(GameTestHelper helper, ResourceKey<Enchantment> key, Holder<MobEffect> effect, int ticks) {
		Pig pig = still(helper, EntityType.PIG);
		ServerPlayer player = player(helper, enchanted(helper, Items.WOODEN_SWORD, key, 3));
		int hits = 1000;
		near(procs(player, pig, effect, hits, true) / (double) hits, 0.45, 0.07, key.location() + " III");
		check(procs(player, pig, effect, 200, false) == 0, key.location() + " never triggers on a weak hit");
		player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, Items.WOODEN_SWORD, key, 1));
		near(procs(player, pig, effect, hits, true) / (double) hits, 0.15, 0.05, key.location() + " I");
		player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, Items.WOODEN_SWORD, key, 3));
		for (int i = 0; i < 200 && procs(player, pig, effect, 1, true) == 0; i++) {
		}
		check(pig.getEffect(effect).getDuration() == ticks && pig.getEffect(effect).getAmplifier() == 0,
				key.location() + " lasts " + ticks + " ticks at level I of the effect, got " + pig.getEffect(effect));
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void serration(GameTestHelper helper) {
		onHit(helper, ModEnchantments.SERRATION, ModEffects.BLEED, 80);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void venom(GameTestHelper helper) {
		onHit(helper, ModEnchantments.VENOM, MobEffects.POISON, 100);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void chill(GameTestHelper helper) {
		onHit(helper, ModEnchantments.CHILL, MobEffects.MOVEMENT_SLOWDOWN, 40);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void concussion(GameTestHelper helper) {
		onHit(helper, ModEnchantments.CONCUSSION, ModEffects.DAZE, 40);
	}

	private static int bleedAfter(ServerPlayer player, LivingEntity target, int hits) {
		target.removeAllEffects();
		for (int i = 0; i < hits; i++) {
			target.setHealth(target.getMaxHealth());
			target.invulnerableTime = 0;
			player.getMainHandItem().setDamageValue(0);
			charge(player, 100);
			player.attack(target);
		}
		return target.hasEffect(ModEffects.BLEED) ? target.getEffect(ModEffects.BLEED).getAmplifier() + 1 : 0;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void serrationStopsAtOneStack(GameTestHelper helper) {
		Pig pig = still(helper, EntityType.PIG);
		ServerPlayer player = player(helper, enchanted(helper, Items.WOODEN_SWORD, ModEnchantments.SERRATION, 3));
		check(bleedAfter(player, pig, 100) == 1, "a sword with Serration never gets past one stack");
		player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, weapon(WeaponType.MORNING_STAR), ModEnchantments.SERRATION, 3));
		check(bleedAfter(player, pig, 100) == 3, "a morning star with it still reaches three");
		Zombie zombie = still(helper, EntityType.ZOMBIE);
		player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, Items.WOODEN_SWORD, ModEnchantments.SERRATION, 3));
		check(bleedAfter(player, zombie, 100) == 0, "undead don't bleed");
		helper.succeed();
	}

	// ---- Executioner, Siphon, Rush ----

	@GameTest(template = EMPTY_STRUCTURE)
	public void executioner(GameTestHelper helper) {
		Pig pig = still(helper, EntityType.PIG);
		ServerPlayer player = player(helper, ItemStack.EMPTY);
		DamageSource source = player.damageSources().playerAttack(player);
		for (int level = 1; level <= 5; level++) {
			ItemStack stack = enchanted(helper, Items.IRON_SWORD, ModEnchantments.EXECUTIONER, level);
			pig.setHealth(pig.getMaxHealth() / 2);
			near(EnchantmentHelper.modifyDamage(helper.getLevel(), stack, pig, source, 5), 5, 0, "at half health");
			pig.setHealth(pig.getMaxHealth() / 2 - 0.5f);
			near(EnchantmentHelper.modifyDamage(helper.getLevel(), stack, pig, source, 5), 5 + 1.25 * level, 0.001, "below half health, level " + level);
		}
		helper.succeed();
	}

	private static void kill(ServerPlayer player, LivingEntity target) {
		target.setHealth(1);
		target.invulnerableTime = 0;
		charge(player, 100);
		player.attack(target);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void siphon(GameTestHelper helper) {
		ServerPlayer player = player(helper, enchanted(helper, Items.IRON_SWORD, ModEnchantments.SIPHON, 3));
		player.setHealth(10);
		Pig pig = still(helper, EntityType.PIG);
		pig.invulnerableTime = 0;
		pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
		pig.setHealth(100);
		charge(player, 100);
		player.attack(pig);
		near(player.getHealth(), 10, 0, "a hit that doesn't kill heals nothing");
		kill(player, pig);
		check(pig.isDeadOrDying(), "the pig died");
		near(player.getHealth(), 13, 0, "a kill heals 3");
		// A sweep over the body that is still falling over.
		pig.deathTime = 5;
		EnchantmentHelper.doPostAttackEffects(helper.getLevel(), pig, player.damageSources().playerAttack(player));
		near(player.getHealth(), 13, 0, "a body heals nothing");
		ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, AT);
		kill(player, stand);
		charge(player, 100);
		player.attack(stand);
		near(player.getHealth(), 13, 0, "an armor stand heals nothing");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rush(GameTestHelper helper) {
		for (int level = 1; level <= 3; level++) {
			ServerPlayer player = player(helper, enchanted(helper, Items.IRON_SWORD, ModEnchantments.RUSH, level));
			kill(player, still(helper, EntityType.PIG));
			var speed = player.getEffect(MobEffects.MOVEMENT_SPEED);
			check(speed != null && speed.getDuration() == 40 * level && speed.getAmplifier() == 0, "Rush " + level + ": Speed I for " + 2 * level + " s, got " + speed);
		}
		helper.succeed();
	}

	// ---- Rope dart ----

	private static ItemStack ropeDart(GameTestHelper helper, int longline, int quickReel) {
		ItemStack stack = enchanted(helper, weapon(WeaponType.ROPE_DART), ModEnchantments.LONGLINE, longline);
		if (quickReel > 0) {
			stack.enchant(holder(helper, ModEnchantments.QUICK_REEL), quickReel);
		}
		return stack;
	}

	/** Throws it the way letting go of use does. */
	private static RopeDart throwDart(ServerPlayer player) {
		ItemStack stack = player.getMainHandItem();
		stack.releaseUsing(player.level(), player, stack.getUseDuration(player) - 20);
		return RopeDart.of(player);
	}

	/** Thrown straight up from above the test (the structure has a ceiling), it comes back once its rope runs out. */
	private static void flies(GameTestHelper helper, int longline, double rope) {
		Vec3 high = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 60, 4)));
		ServerPlayer player = player(helper, high, ropeDart(helper, longline, 0));
		player.setNoGravity(true);
		player.setXRot(-90);
		RopeDart dart = throwDart(player);
		check(dart != null, "the dart is out");
		near(dart.maxRope(), rope, 0, "rope length");
		double[] farthest = {0};
		helper.onEachTick(() -> {
			player.moveTo(high.x, high.y, high.z, 0, -90);
			player.setDeltaMovement(Vec3.ZERO);
			farthest[0] = Math.max(farthest[0], player.distanceTo(dart));
			if (!dart.isRemoved()) {
				check(RopeDart.of(player) == dart, "a dart " + farthest[0] + " blocks out is still found, so no second one can be thrown");
			}
		});
		helper.runAfterDelay(40, () -> {
			check(dart.isRemoved(), "it came back");
			check(farthest[0] > rope && farthest[0] < rope + 3, "it turned back at " + rope + " blocks, got " + farthest[0]);
			check(RopeDart.of(player) == null, "nothing is left out");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ropeWithoutLongline(GameTestHelper helper) {
		flies(helper, 0, 12);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void longline1(GameTestHelper helper) {
		flies(helper, 1, 16);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void longline2(GameTestHelper helper) {
		flies(helper, 2, 20);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void longline3(GameTestHelper helper) {
		flies(helper, 3, 24);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ropeNumbers(GameTestHelper helper) {
		ServerPlayer player = player(helper, ItemStack.EMPTY);
		double[] drag = {0.35, 0.45, 0.55, 0.65};
		double[] climb = {0.15, 0.20, 0.25, 0.30};
		for (int level = 0; level <= 3; level++) {
			RopeDart dart = new RopeDart(helper.getLevel(), player, ropeDart(helper, 0, level), 1);
			near(dart.dragSpeed(), drag[level], 1.0e-6, "drag speed at " + level);
			near(dart.climbSpeed(), climb[level], 1.0e-6, "climb speed at " + level);
		}
		near(RopeDart.ropeLength(ropeDart(helper, 255, 0)), 24, 0, "a command-made level 255 counts as III");
		helper.succeed();
	}

	/** Hits a pig 6 blocks away, then holds use: how far the pig is pulled in 8 ticks. */
	private static void drags(GameTestHelper helper, int quickReel, double perTick) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
		Vec3 from = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 1, 0)));
		ServerPlayer player = player(helper, from, ropeDart(helper, 0, quickReel));
		Pig pig = helper.spawn(EntityType.PIG, new BlockPos(4, 1, 7));
		pig.removeAllGoals(goal -> true);
		pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
		pig.setHealth(100);
		player.setXRot(8);
		RopeDart dart = throwDart(player);
		check(dart != null, "the dart is out");
		double[] start = {0};
		helper.runAfterDelay(20, () -> {
			check(dart.isTethered(), "the pig is tethered");
			ItemStack stack = player.getMainHandItem();
			stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
			check(player.isUsingItem(), "holding use drags");
		});
		helper.runAfterDelay(22, () -> start[0] = pig.getZ());
		helper.runAfterDelay(27, () -> {
			near((start[0] - pig.getZ()) / 5, perTick, 0.05, "blocks per tick with Quick Reel " + quickReel);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void dragWithoutQuickReel(GameTestHelper helper) {
		drags(helper, 0, 0.35);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void quickReel3(GameTestHelper helper) {
		drags(helper, 3, 0.65);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ropeDartHitsCarryTheMeleeEnchantments(GameTestHelper helper) {
		ItemStack stack = ropeDart(helper, 1, 1);
		stack.enchant(holder(helper, ModEnchantments.SIPHON), 2);
		ServerPlayer player = player(helper, stack);
		player.setHealth(10);
		Pig pig = still(helper, EntityType.PIG);
		pig.setHealth(1);
		player.setXRot(25);
		throwDart(player);
		helper.runAfterDelay(10, () -> {
			check(pig.isDeadOrDying(), "the dart killed the pig");
			near(player.getHealth(), 12, 0, "and Siphon II healed 2");
			helper.succeed();
		});
	}
}
