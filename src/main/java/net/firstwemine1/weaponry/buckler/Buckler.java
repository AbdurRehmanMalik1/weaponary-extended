package net.firstwemine1.weaponry.buckler;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.DamageSource;
import net.minecraft.potion.EffectInstance;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.vector.Vector3d;

/**
 * The buckler: a quick parry for the off hand. See pixel-art/weaponry/docs/hold-the-line.md §2.
 *
 * <ul>
 * <li><b>Deflect:</b> while raised ({@link #DEFLECT_TICKS}), a frontal melee hit is cancelled, and the attacker is
 * knocked back and dazed; a frontal projectile does no damage and bounces off (vanilla bounces an arrow whose hit
 * fails). 1 durability per catch. {@link #COOLDOWN} after it comes down.</li>
 * <li><b>Knocked Aside:</b> a melee hit from something that disables shields (an axe, a Shield Breaker weapon) gets
 * through in full and puts the buckler on {@link #KNOCKED_ASIDE_COOLDOWN}.</li>
 * <li><b>Light:</b> no slowdown while raised (client: WeaponryClient.bowWalkSpeed).</li>
 * </ul>
 */
public final class Buckler {
	public static final String ID = "buckler";
	// Made during registration (RegistryEvent.Register): items can only be created while the registry is open.
	public static BucklerItem ITEM;
	public static final int DEFLECT_TICKS = 8;
	public static final int COOLDOWN = 20;
	public static final int KNOCKED_ASIDE_COOLDOWN = 100;
	public static final int DAZE_TICKS = 40;
	public static final double KNOCKBACK = 0.6;

	private Buckler() {
	}

	public static void register(IEventBus modBus) {
		modBus.addGenericListener(net.minecraft.item.Item.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.item.Item> event) -> {
			ITEM = new BucklerItem(new Item.Properties().tab(net.firstwemine1.weaponry.item.ModItems.TAB));
			event.getRegistry().register(ITEM.setRegistryName(Weaponry.id(ID)));
		});
		// The deflect: cancel a frontal hit on a raised buckler before it does anything.
		MinecraftForge.EVENT_BUS.addListener((LivingAttackEvent event) -> {
			if (!event.getEntityLiving().level.isClientSide() && !event.isCanceled()
					&& !allowDamage(event.getEntityLiving(), event.getSource(), event.getAmount())) {
				event.setCanceled(true);
			}
		});
	}

	/** Whether {@code entity} has a buckler raised right now. */
	public static boolean raised(LivingEntity entity) {
		return entity.isUsingItem() && entity.getUseItem().getItem() instanceof BucklerItem;
	}

	static void endDeflect(LivingEntity user) {
		if (user instanceof PlayerEntity) {
			((PlayerEntity) user).getCooldowns().addCooldown(ITEM, COOLDOWN);
		}
	}

	/** {@code LivingAttackEvent}: whether the hit goes ahead; a raised buckler turns aside a frontal hit. */
	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof PlayerEntity) || !raised(entity) || source.isBypassArmor()) {
			return true;
		}
		PlayerEntity player = (PlayerEntity) entity;
		Entity direct = source.getDirectEntity();
		LivingEntity attacker = direct instanceof LivingEntity && source.getEntity() == direct ? (LivingEntity) direct : null;
		if (attacker == null && !(direct instanceof ProjectileEntity)) {
			return true;
		}
		Vector3d toSource = direct.position().subtract(player.position()).multiply(1, 0, 1);
		Vector3d facing = player.getViewVector(1.0f).multiply(1, 0, 1);
		if (toSource.dot(facing) <= 0) {
			return true;
		}

		if (attacker != null && attacker.getMainHandItem().canDisableShield(player.getUseItem(), player, attacker)) {
			// Knocked Aside. Lowered first, so vanilla's shield check doesn't block the hit either.
			player.stopUsingItem();
			player.getCooldowns().addCooldown(ITEM, KNOCKED_ASIDE_COOLDOWN);
			player.level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.SHIELD_BREAK, SoundCategory.PLAYERS, 0.8f, 1.3f);
			return true;
		}

		ItemStack buckler = player.getUseItem();
		EquipmentSlotType slot = player.getUsedItemHand() == Hand.MAIN_HAND ? EquipmentSlotType.MAINHAND : EquipmentSlotType.OFFHAND;
		if (attacker != null) {
			// A melee catch ends the parry; a projectile leaves it up for the rest of the window.
			buckler.hurtAndBreak(1, player, broken -> broken.broadcastBreakEvent(slot));
			player.stopUsingItem();
			player.getCooldowns().addCooldown(ITEM, COOLDOWN);
			attacker.knockback((float) KNOCKBACK, player.getX() - attacker.getX(), player.getZ() - attacker.getZ());
			attacker.addEffect(new EffectInstance(ModEffects.DAZE.get(), DAZE_TICKS));
		} else {
			buckler.hurtAndBreak(1, player, broken -> broken.broadcastBreakEvent(slot));
		}
		player.level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.SHIELD_BLOCK, SoundCategory.PLAYERS, 1.0f, 1.4f);
		if (player.level instanceof ServerWorld) {
			ServerWorld level = (ServerWorld) player.level;
			Vector3d spark = player.getEyePosition(1.0f).add(player.getViewVector(1.0f).scale(0.7));
			level.sendParticles(ParticleTypes.CRIT, spark.x, spark.y - 0.4, spark.z, 6, 0.2, 0.2, 0.2, 0.2);
		}
		return false;
	}
}
