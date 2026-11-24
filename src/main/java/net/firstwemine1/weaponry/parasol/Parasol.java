package net.firstwemine1.weaponry.parasol;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.ModComponents;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The parasol's rules, shared by server and client.
 *
 * <ul>
 * <li><b>Canopy:</b> held open on the ground, the player ducks under it. The hitbox is 1.1 blocks tall at the
 * default tilt and grows to 1.5 as the parasol tips back and the player sits up. Projectiles that meet the
 * canopy bounce off; the server checks them against the canopy's own shape, a disc where it's drawn.</li>
 * <li><b>Tilt:</b> scrolling tips it between {@link ParasolPoseData#FRONT} and {@link ParasolPoseData#BACK}.</li>
 * <li><b>Folded:</b> a melee hit lands in full and snaps it shut, with a short cooldown.</li>
 * <li><b>Drift:</b> held open in the air, the fall is capped and there's no fall damage.</li>
 * </ul>
 */
public final class Parasol {
	// Made during registration (RegisterEvent): items can only be created while the registry is open.
	public static ParasolItem ITEM;
	/** The parasol snapping open. */
	public static final SoundEvent OPEN_SOUND = SoundEvent.createVariableRangeEvent(Weaponry.id("item.parasol.open"));
	/** Rain on the open canopy, looped by the client (see ParasolRainSound). */
	public static final SoundEvent RAIN_SOUND = SoundEvent.createVariableRangeEvent(Weaponry.id("item.parasol.rain"));
	/** Ticks the parasol stays shut after a melee hit folds it. */
	public static final int FOLD_COOLDOWN = 30;
	/** Drift's fastest fall, blocks per tick (2 blocks a second). */
	public static final double DRIFT_FALL = 0.1;
	/** How much speed a projectile keeps when it bounces off. */
	private static final double BOUNCE = 0.3;
	/** Projectiles this close (blocks) are checked each tick: an arrow covers about 3 blocks a tick. */
	private static final double SCAN = 6.0;

	private Parasol() {
	}

	public static void register(IEventBus modBus) {
		modBus.addListener((RegisterEvent event) -> {
			event.register(Registries.SOUND_EVENT, helper -> {
				helper.register(OPEN_SOUND.location(), OPEN_SOUND);
				helper.register(RAIN_SOUND.location(), RAIN_SOUND);
			});
			event.register(Registries.ITEM, helper -> {
				ITEM = new ParasolItem(new Item.Properties()
						.setId(ResourceKey.create(Registries.ITEM, Weaponry.id(ParasolItem.ID))));
				helper.register(Weaponry.id(ParasolItem.ID), ITEM);
			});
		});
		modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").playToServer(ParasolTiltPayload.TYPE, ParasolTiltPayload.CODEC,
				(payload, context) -> {
					if (context.player() instanceof ServerPlayer player && canopy(player)) {
						openStack(player).set(ModComponents.PARASOL_TILT, clamp(payload.tilt()));
					}
				}));
		// Before anything moves this tick: a projectile whose next step crosses a canopy bounces off it.
		NeoForge.EVENT_BUS.addListener((LevelTickEvent.Pre tick) -> {
			if (tick.getLevel() instanceof ServerLevel level) {
				deflectAll(level);
			}
		});
		NeoForge.EVENT_BUS.addListener((LivingIncomingDamageEvent event) -> {
			if (event.getEntity() instanceof Player player && !player.level().isClientSide() && open(player) && isMelee(event.getSource())) {
				fold(player);
			}
		});
	}

	/** The parasol this entity holds open, or {@link ItemStack#EMPTY}. */
	public static ItemStack openStack(LivingEntity entity) {
		if (entity.isUsingItem() && entity.getUseItem().getItem() instanceof ParasolItem) {
			return entity.getUseItem();
		}
		return ItemStack.EMPTY;
	}

	/**
	 * Whether {@code stack} is the parasol this entity holds open, judged by the hand in use rather than the exact
	 * stack object: every durability or tilt change makes the server send a new stack, and for a frame or two the
	 * one the entity is "using" is still the old copy.
	 */
	public static boolean openIn(LivingEntity entity, ItemStack stack) {
		return open(entity) && entity.getItemInHand(entity.getUsedItemHand()) == stack;
	}

	public static boolean open(LivingEntity entity) {
		return !openStack(entity).isEmpty();
	}

	/** Open on the ground: ducking under the canopy. */
	public static boolean canopy(LivingEntity entity) {
		return open(entity) && entity.onGround() && !entity.isInWater() && !entity.isPassenger() && !entity.isFallFlying();
	}

	/** Open in the air: Drift. */
	public static boolean drifting(LivingEntity entity) {
		return open(entity) && !entity.onGround() && !entity.isInWater() && !entity.isPassenger() && !entity.isFallFlying();
	}

	/** The stack's tilt, in degrees up from the forward horizontal. */
	public static int tilt(ItemStack stack) {
		return clamp(stack.getOrDefault(ModComponents.PARASOL_TILT, ParasolPoseData.DEFAULT));
	}

	/** Within the limits, on a scroll step. */
	public static int clamp(int tilt) {
		int steps = Math.round((tilt - ParasolPoseData.FRONT) / (float) ParasolPoseData.STEP);
		return Mth.clamp(ParasolPoseData.FRONT + steps * ParasolPoseData.STEP, ParasolPoseData.FRONT, ParasolPoseData.BACK);
	}

	private static float[] row(LivingEntity entity) {
		return ParasolPoseData.ROWS[tilt(openStack(entity)) - ParasolPoseData.FRONT];
	}

	/** The hitbox height under the canopy, blocks. */
	public static float canopyHeight(LivingEntity entity) {
		return row(entity)[ParasolPoseData.HITBOX];
	}

	public static EntityDimensions canopyDimensions(LivingEntity entity) {
		float height = canopyHeight(entity);
		return EntityDimensions.scalable(0.6f, height).withEyeHeight(height - 0.2f);
	}

	// ---- Projectiles ----

	private static void deflectAll(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (canopy(player) && !player.isSpectator()) {
				deflect(level, player);
			}
		}
	}

	/**
	 * The canopy as a disc at its rim, in the world: {centre, outward facing}. A shot from outside that gets
	 * under the canopy has to cross this disc.
	 */
	public static Vec3[] disc(LivingEntity entity) {
		float[] row = row(entity);
		int d = ParasolPoseData.DISC;
		float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
		Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
		Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
		Vec3 up = new Vec3(0, 1, 0);
		Vec3 centre = entity.position().add(forward.scale(row[d])).add(right.scale(row[d + 1])).add(up.scale(row[d + 2]));
		Vec3 normal = forward.scale(row[d + 3]).add(right.scale(row[d + 4])).add(up.scale(row[d + 5])).normalize();
		return new Vec3[] {centre, normal};
	}

	private static void deflect(ServerLevel level, ServerPlayer player) {
		Vec3[] disc = disc(player);
		Vec3 centre = disc[0];
		Vec3 normal = disc[1];
		for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(SCAN),
				p -> p.getOwner() != player && !p.isRemoved())) {
			Vec3 motion = projectile.getDeltaMovement();
			if (motion.lengthSqr() < 1.0E-4) {
				continue;
			}
			Vec3 from = projectile.position();
			double before = normal.dot(from.subtract(centre));
			double after = normal.dot(from.add(motion).subtract(centre));
			// Only from the outside of the canopy, through it: never from underneath.
			if (before <= 0 || after > 0) {
				continue;
			}
			Vec3 hit = from.add(motion.scale(before / (before - after)));
			if (hit.distanceTo(centre) > ParasolPoseData.RADIUS) {
				continue;
			}
			Vec3 bounced = motion.subtract(normal.scale(2 * motion.dot(normal))).scale(BOUNCE);
			projectile.setPos(hit.add(normal.scale(0.15)));
			projectile.setDeltaMovement(bounced);
			projectile.needsSync = true;
			ItemStack stack = openStack(player);
			stack.hurtAndBreak(1, player, player.getUsedItemHand() == InteractionHand.MAIN_HAND
					? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
			level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8f,
					1.2f + level.getRandom().nextFloat() * 0.3f);
		}
	}

	// ---- Melee ----

	/** Hit by something swinging at you, not shooting. */
	private static boolean isMelee(DamageSource source) {
		return source.getDirectEntity() instanceof LivingEntity && source.getDirectEntity() == source.getEntity()
				&& !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.IS_EXPLOSION);
	}

	/** Snaps the parasol shut. The client sees the cooldown and lets go of use too. */
	public static void fold(Player player) {
		player.getCooldowns().addCooldown(ITEM.getDefaultInstance(), FOLD_COOLDOWN);
		player.stopUsingItem();
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(),
				SoundSource.PLAYERS, 1.0f, 1.4f);
	}
}
