package net.firstwemine1.weaponry.e2e;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.firstwemine1.weaponry.enchantment.ModEnchantments;
import net.firstwemine1.weaponry.entity.RopeDart;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.firstwemine1.weaponry.item.WeaponMaterial;
import net.firstwemine1.weaponry.item.WeaponType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What Fabric's EnchantmentGameTest covers, run by the real player of a client check: who takes the enchantments and
 * what they do. This loader has no game tests. The rope dart itself is thrown in {@link RopeDartClientE2E}.
 */
public final class EnchantmentChecks {
	/** The one player there is, and a spot of level ground at {@code origin}. */
	private record Scene(ServerPlayer player, BlockPos origin) {
		ServerLevel getLevel() {
			return (ServerLevel) player.level();
		}

		BlockPos absolutePos(BlockPos pos) {
			return origin.offset(pos);
		}

		ServerPlayer makeMockServerPlayerInLevel() {
			player.removeAllEffects();
			player.setHealth(player.getMaxHealth());
			return player;
		}

		<T extends Entity> T spawn(EntityType<T> type, BlockPos at) {
			T entity = type.create(getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			BlockPos pos = absolutePos(at);
			entity.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
			getLevel().addFreshEntity(entity);
			return entity;
		}
	}

	/** Runs every check on the server thread; each failure is added to {@code failures}. */
	static void runAll(ServerPlayer player, BlockPos origin, Consumer<String> failures) {
		Scene scene = new Scene(player, origin);
		run(scene, failures, "enchantingTable", EnchantmentChecks::enchantingTable);
		run(scene, failures, "anvilRules", EnchantmentChecks::anvilRules);
		run(scene, failures, "serration", EnchantmentChecks::serration);
		run(scene, failures, "venom", EnchantmentChecks::venom);
		run(scene, failures, "chill", EnchantmentChecks::chill);
		run(scene, failures, "concussion", EnchantmentChecks::concussion);
		run(scene, failures, "serrationStopsAtOneStack", EnchantmentChecks::serrationStopsAtOneStack);
		run(scene, failures, "executioner", EnchantmentChecks::executioner);
		run(scene, failures, "siphon", EnchantmentChecks::siphon);
		run(scene, failures, "rush", EnchantmentChecks::rush);
		run(scene, failures, "ropeNumbers", EnchantmentChecks::ropeNumbers);
		Weaponry.LOGGER.info("ENCHANTMENT CHECKS DONE: 11");
	}

	private static void run(Scene scene, Consumer<String> failures, String name, Consumer<Scene> check) {
		try {
			check.accept(scene);
		} catch (RuntimeException e) {
			Weaponry.LOGGER.error("Enchantment check {} failed", name, e);
			failures.accept(name + ": " + e.getMessage());
		} finally {
			for (LivingEntity entity : scene.getLevel().getEntitiesOfClass(LivingEntity.class, new AABB(scene.origin()).inflate(12), entity -> !(entity instanceof ServerPlayer))) {
				entity.discard();
			}
			scene.player().removeAllEffects();
		}
	}

	private static final BlockPos AT = new BlockPos(4, 1, 4);
	private static final List<ResourceKey<Enchantment>> MELEE = List.of(ModEnchantments.SERRATION, ModEnchantments.VENOM,
			ModEnchantments.CHILL, ModEnchantments.CONCUSSION, ModEnchantments.EXECUTIONER, ModEnchantments.SIPHON, ModEnchantments.RUSH);
	private static final List<ResourceKey<Enchantment>> ROPE = List.of(ModEnchantments.LONGLINE, ModEnchantments.QUICK_REEL);

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new IllegalStateException(message);
		}
	}

	private static void near(double actual, double expected, double margin, String what) {
		check(Math.abs(actual - expected) <= margin, what + ": expected " + expected + " (+-" + margin + "), got " + actual);
	}

	private static Holder<Enchantment> holder(Scene helper, ResourceKey<Enchantment> key) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	private static ItemStack enchanted(Scene helper, Item item, ResourceKey<Enchantment> key, int level) {
		ItemStack stack = new ItemStack(item);
		if (level > 0) {
			stack.enchant(holder(helper, key), level);
		}
		return stack;
	}

	private static Item weapon(WeaponType type) {
		return ModItems.get(type, WeaponMaterial.IRON);
	}

	private static ServerPlayer player(Scene helper, Vec3 pos, ItemStack held) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		player.snapTo(pos.x, pos.y, pos.z, 0, 0);
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		return player;
	}

	private static ServerPlayer player(Scene helper, ItemStack held) {
		return player(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 1, 2))), held);
	}

	private static <T extends LivingEntity> T still(Scene helper, EntityType<T> type) {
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
			target.damageCooldownTime = 0;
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

	private static Set<ResourceKey<Enchantment>> offered(Scene helper, Item item) {
		var table = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(EnchantmentTags.IN_ENCHANTING_TABLE);
		Set<ResourceKey<Enchantment>> keys = new java.util.HashSet<>();
		for (int cost = 1; cost <= 50; cost++) {
			for (EnchantmentInstance instance : EnchantmentHelper.getAvailableEnchantmentResults(cost, new ItemStack(item), table.stream())) {
				keys.add(instance.enchantment().unwrapKey().orElseThrow());
			}
		}
		return keys;
	}

	private static void enchantingTable(Scene helper) {
		for (Item item : List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.MACE, Items.BOW, Items.TRIDENT, Items.IRON_CHESTPLATE, Items.IRON_PICKAXE)) {
			Set<String> ours = offered(helper, item).stream().map(key -> key.identifier().getNamespace()).filter(Weaponry.MOD_ID::equals).collect(Collectors.toSet());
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
			check(!holder(helper, key).is(EnchantmentTags.TRADEABLE), key.identifier() + " isn't sold by librarians");
			check(holder(helper, key).is(EnchantmentTags.ON_RANDOM_LOOT), key.identifier() + " is found in loot");
		}
	}

	/** What an anvil makes of {@code base} and a book, empty if it refuses. */
	private static ItemStack anvil(Scene helper, ItemStack base, ResourceKey<Enchantment> key, int level) {
		ServerPlayer player = player(helper, ItemStack.EMPTY);
		player.giveExperienceLevels(100);
		AnvilMenu menu = new AnvilMenu(0, player.getInventory());
		menu.getSlot(0).set(base);
		menu.getSlot(1).set(EnchantmentHelper.createBook(new EnchantmentInstance(holder(helper, key), level)));
		menu.createResult();
		return menu.getSlot(2).getItem();
	}

	private static void anvilTakes(Scene helper, ItemStack base, ResourceKey<Enchantment> key, boolean takes) {
		ItemStack result = anvil(helper, base.copy(), key, 1);
		check((ModEnchantments.level(result, key) == 1) == takes, "anvil: " + base + " " + base.getEnchantments() + (takes ? " takes " : " refuses ") + key.identifier());
	}

	private static void anvilRules(Scene helper) {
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
	}

	// ---- Effects on hit, on a vanilla sword (another mod's weapon goes through the same attack) ----

	private static void onHit(Scene helper, ResourceKey<Enchantment> key, Holder<MobEffect> effect, int ticks) {
		Pig pig = still(helper, EntityTypes.PIG);
		ServerPlayer player = player(helper, enchanted(helper, Items.WOODEN_SWORD, key, 3));
		int hits = 1000;
		near(procs(player, pig, effect, hits, true) / (double) hits, 0.45, 0.07, key.identifier() + " III");
		check(procs(player, pig, effect, 200, false) == 0, key.identifier() + " never triggers on a weak hit");
		player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, Items.WOODEN_SWORD, key, 1));
		near(procs(player, pig, effect, hits, true) / (double) hits, 0.15, 0.05, key.identifier() + " I");
		player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, Items.WOODEN_SWORD, key, 3));
		for (int i = 0; i < 200 && procs(player, pig, effect, 1, true) == 0; i++) {
		}
		check(pig.getEffect(effect).getDuration() == ticks && pig.getEffect(effect).getAmplifier() == 0,
				key.identifier() + " lasts " + ticks + " ticks at level I of the effect, got " + pig.getEffect(effect));
	}

	private static void serration(Scene helper) {
		onHit(helper, ModEnchantments.SERRATION, ModEffects.BLEED, 80);
	}

	private static void venom(Scene helper) {
		onHit(helper, ModEnchantments.VENOM, MobEffects.POISON, 100);
	}

	private static void chill(Scene helper) {
		onHit(helper, ModEnchantments.CHILL, MobEffects.SLOWNESS, 40);
	}

	private static void concussion(Scene helper) {
		onHit(helper, ModEnchantments.CONCUSSION, ModEffects.DAZE, 40);
	}

	private static int bleedAfter(ServerPlayer player, LivingEntity target, int hits) {
		target.removeAllEffects();
		for (int i = 0; i < hits; i++) {
			target.setHealth(target.getMaxHealth());
			target.damageCooldownTime = 0;
			player.getMainHandItem().setDamageValue(0);
			charge(player, 100);
			player.attack(target);
		}
		return target.hasEffect(ModEffects.BLEED) ? target.getEffect(ModEffects.BLEED).getAmplifier() + 1 : 0;
	}

	private static void serrationStopsAtOneStack(Scene helper) {
		Pig pig = still(helper, EntityTypes.PIG);
		ServerPlayer player = player(helper, enchanted(helper, Items.WOODEN_SWORD, ModEnchantments.SERRATION, 3));
		check(bleedAfter(player, pig, 100) == 1, "a sword with Serration never gets past one stack");
		player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, weapon(WeaponType.MORNING_STAR), ModEnchantments.SERRATION, 3));
		check(bleedAfter(player, pig, 100) == 3, "a morning star with it still reaches three");
		Zombie zombie = still(helper, EntityTypes.ZOMBIE);
		player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, Items.WOODEN_SWORD, ModEnchantments.SERRATION, 3));
		check(bleedAfter(player, zombie, 100) == 0, "undead don't bleed");
	}

	// ---- Executioner, Siphon, Rush ----

	private static void executioner(Scene helper) {
		Pig pig = still(helper, EntityTypes.PIG);
		ServerPlayer player = player(helper, ItemStack.EMPTY);
		DamageSource source = player.damageSources().playerAttack(player);
		for (int level = 1; level <= 5; level++) {
			ItemStack stack = enchanted(helper, Items.IRON_SWORD, ModEnchantments.EXECUTIONER, level);
			pig.setHealth(pig.getMaxHealth() / 2);
			near(EnchantmentHelper.modifyDamage(helper.getLevel(), stack, pig, source, 5), 5, 0, "at half health");
			pig.setHealth(pig.getMaxHealth() / 2 - 0.5f);
			near(EnchantmentHelper.modifyDamage(helper.getLevel(), stack, pig, source, 5), 5 + 1.25 * level, 0.001, "below half health, level " + level);
		}
	}

	private static void kill(ServerPlayer player, LivingEntity target) {
		target.setHealth(1);
		target.damageCooldownTime = 0;
		charge(player, 100);
		player.attack(target);
	}

	private static void siphon(Scene helper) {
		ServerPlayer player = player(helper, enchanted(helper, Items.IRON_SWORD, ModEnchantments.SIPHON, 3));
		player.setHealth(10);
		Pig pig = still(helper, EntityTypes.PIG);
		pig.damageCooldownTime = 0;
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
		ArmorStand stand = helper.spawn(EntityTypes.ARMOR_STAND, AT);
		kill(player, stand);
		charge(player, 100);
		player.attack(stand);
		near(player.getHealth(), 13, 0, "an armor stand heals nothing");
	}

	private static void rush(Scene helper) {
		for (int level = 1; level <= 3; level++) {
			ServerPlayer player = player(helper, enchanted(helper, Items.IRON_SWORD, ModEnchantments.RUSH, level));
			kill(player, still(helper, EntityTypes.PIG));
			var speed = player.getEffect(MobEffects.SPEED);
			check(speed != null && speed.getDuration() == 40 * level && speed.getAmplifier() == 0, "Rush " + level + ": Speed I for " + 2 * level + " s, got " + speed);
		}
	}

	// ---- Rope dart ----

	private static ItemStack ropeDart(Scene helper, int longline, int quickReel) {
		ItemStack stack = enchanted(helper, weapon(WeaponType.ROPE_DART), ModEnchantments.LONGLINE, longline);
		if (quickReel > 0) {
			stack.enchant(holder(helper, ModEnchantments.QUICK_REEL), quickReel);
		}
		return stack;
	}

	private static void ropeNumbers(Scene helper) {
		ServerPlayer player = player(helper, ItemStack.EMPTY);
		double[] drag = {0.35, 0.45, 0.55, 0.65};
		double[] climb = {0.15, 0.20, 0.25, 0.30};
		for (int level = 0; level <= 3; level++) {
			RopeDart dart = new RopeDart(helper.getLevel(), player, ropeDart(helper, 0, level), 1);
			near(dart.dragSpeed(), drag[level], 1.0e-6, "drag speed at " + level);
			near(dart.climbSpeed(), climb[level], 1.0e-6, "climb speed at " + level);
		}
		near(RopeDart.ropeLength(ropeDart(helper, 255, 0)), 24, 0, "a command-made level 255 counts as III");
	}
}
