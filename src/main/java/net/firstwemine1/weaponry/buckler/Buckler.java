package net.firstwemine1.weaponry.buckler;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The buckler: a quick parry for the off hand. See pixel-art/weaponry/docs/hold-the-line.md §2.
 *
 * <ul>
 * <li><b>Deflect:</b> while raised ({@link #DEFLECT_TICKS}), a frontal melee hit is cancelled, and the attacker is
 * knocked back and dazed; a frontal projectile does no damage and bounces off (vanilla bounces an arrow whose hit
 * fails). 1 durability per catch. {@link #COOLDOWN} after it comes down.</li>
 * <li><b>Knocked Aside:</b> a melee hit from something that disables shields (an axe, a Shield Breaker weapon) gets
 * through in full and puts the buckler on {@link #KNOCKED_ASIDE_COOLDOWN}.</li>
 * <li><b>Light:</b> no slowdown while raised (the item's use_effects component).</li>
 * </ul>
 */
public final class Buckler {
	public static final String ID = "buckler";
	// Made during registration (RegisterEvent): items can only be created while the registry is open.
	public static BucklerItem ITEM;
	public static final int DEFLECT_TICKS = 8;
	public static final int COOLDOWN = 20;
	public static final int KNOCKED_ASIDE_COOLDOWN = 100;
	public static final int DAZE_TICKS = 40;
	public static final double KNOCKBACK = 0.6;

	private Buckler() {
	}

	public static void register(IEventBus modBus) {
		modBus.addListener((RegisterEvent event) -> event.register(Registries.ITEM, helper -> {
			ITEM = new BucklerItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, Weaponry.id(ID))));
			helper.register(Weaponry.id(ID), ITEM);
		}));
		// The deflect: cancel a frontal hit on a raised buckler before it does anything.
		NeoForge.EVENT_BUS.addListener((LivingIncomingDamageEvent event) -> {
			if (!event.getEntity().level().isClientSide() && !event.isCanceled()
					&& !allowDamage(event.getEntity(), event.getSource(), event.getAmount())) {
				event.setCanceled(true);
			}
		});
	}

	/** Whether {@code entity} has a buckler raised right now. */
	public static boolean raised(LivingEntity entity) {
		return entity.isUsingItem() && entity.getUseItem().getItem() instanceof BucklerItem;
	}

	static void endDeflect(LivingEntity user) {
		if (user instanceof Player player) {
			player.getCooldowns().addCooldown(ITEM.getDefaultInstance(), COOLDOWN);
		}
	}

	/** An axe or Shield Breaker: its {@code weapon} component disables blocking. */
	private static boolean disablesShields(LivingEntity attacker) {
		net.minecraft.world.item.component.Weapon weapon = attacker.getWeaponItem().get(net.minecraft.core.component.DataComponents.WEAPON);
		return weapon != null && weapon.disableBlockingForSeconds() > 0;
	}

	/** {@code LivingIncomingDamageEvent}: whether the hit goes ahead; a raised buckler turns aside a frontal hit. */
	static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof Player player) || !raised(player) || source.is(DamageTypeTags.BYPASSES_SHIELD)) {
			return true;
		}
		Entity direct = source.getDirectEntity();
		LivingEntity attacker = direct instanceof LivingEntity living && source.getEntity() == living ? living : null;
		if (attacker == null && !(direct instanceof Projectile)) {
			return true;
		}
		Vec3 toSource = direct.position().subtract(player.position()).multiply(1, 0, 1);
		Vec3 facing = player.getViewVector(1.0f).multiply(1, 0, 1);
		if (toSource.dot(facing) <= 0) {
			return true;
		}

		if (attacker != null && disablesShields(attacker)) {
			// Knocked Aside. Lowered first, so vanilla's shield check doesn't block the hit either.
			player.stopUsingItem();
			player.getCooldowns().addCooldown(ITEM.getDefaultInstance(), KNOCKED_ASIDE_COOLDOWN);
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 0.8f, 1.3f);
			return true;
		}

		ItemStack buckler = player.getUseItem();
		EquipmentSlot slot = player.getUsedItemHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
		if (attacker != null) {
			// A melee catch ends the parry; a projectile leaves it up for the rest of the window.
			buckler.hurtAndBreak(1, player, slot);
			player.stopUsingItem();
			player.getCooldowns().addCooldown(ITEM.getDefaultInstance(), COOLDOWN);
			attacker.knockback(KNOCKBACK, player.getX() - attacker.getX(), player.getZ() - attacker.getZ(),
					player.damageSources().playerAttack(player), 0.0f);
			attacker.addEffect(new MobEffectInstance(ModEffects.DAZE, DAZE_TICKS), player);
		} else {
			buckler.hurtAndBreak(1, player, slot);
		}
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0f, 1.4f);
		if (player.level() instanceof ServerLevel level) {
			Vec3 spark = player.getEyePosition().add(player.getViewVector(1.0f).scale(0.7));
			level.sendParticles(ParticleTypes.CRIT, spark.x, spark.y - 0.4, spark.z, 6, 0.2, 0.2, 0.2, 0.2);
		}
		return false;
	}
}
