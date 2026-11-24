package net.firstwemine1.weaponry.parasol;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.ModComponents;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.Hand;
import net.minecraft.util.DamageSource;
import net.minecraft.entity.EntitySize;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.vector.Vector3d;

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
	public static final SoundEvent OPEN_SOUND = new SoundEvent(Weaponry.id("item.parasol.open"));
	/** Rain on the open canopy, looped by the client (see ParasolRainSound). */
	public static final SoundEvent RAIN_SOUND = new SoundEvent(Weaponry.id("item.parasol.rain"));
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
		ParasolPlayerEvents.register();
		modBus.addGenericListener(net.minecraft.util.SoundEvent.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.util.SoundEvent> event) -> {
			event.getRegistry().register(OPEN_SOUND.setRegistryName(OPEN_SOUND.getLocation()));
			event.getRegistry().register(RAIN_SOUND.setRegistryName(RAIN_SOUND.getLocation()));
		});
		modBus.addGenericListener(net.minecraft.item.Item.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.item.Item> event) -> {
			ITEM = new ParasolItem(new Item.Properties().tab(net.firstwemine1.weaponry.item.ModItems.TAB));
			event.getRegistry().register(ITEM.setRegistryName(Weaponry.id(ParasolItem.ID)));
		});
		ParasolTiltPayload.register((payload, player) -> {
			if (canopy(player)) {
				ModComponents.set(openStack(player), ModComponents.PARASOL_TILT, clamp(payload.tilt()));
			}
		});
		// Before anything moves this tick: a projectile whose next step crosses a canopy bounces off it.
		MinecraftForge.EVENT_BUS.addListener((TickEvent.WorldTickEvent tick) -> {
			if (tick.phase == TickEvent.Phase.START && tick.world instanceof ServerWorld) {
				deflectAll((ServerWorld) tick.world);
			}
		});
		MinecraftForge.EVENT_BUS.addListener((LivingAttackEvent event) -> {
			if (event.getEntityLiving() instanceof PlayerEntity && !event.getEntityLiving().level.isClientSide()
					&& open(event.getEntityLiving()) && isMelee(event.getSource())) {
				fold((PlayerEntity) event.getEntityLiving());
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
		return open(entity) && entity.isOnGround() && !entity.isInWater() && !entity.isPassenger() && !entity.isFallFlying();
	}

	/** Open in the air: Drift. */
	public static boolean drifting(LivingEntity entity) {
		return open(entity) && !entity.isOnGround() && !entity.isInWater() && !entity.isPassenger() && !entity.isFallFlying();
	}

	/** The stack's tilt, in degrees up from the forward horizontal. */
	public static int tilt(ItemStack stack) {
		return clamp(ModComponents.getOrDefault(stack, ModComponents.PARASOL_TILT, ParasolPoseData.DEFAULT));
	}

	/** Within the limits, on a scroll step. */
	public static int clamp(int tilt) {
		int steps = Math.round((tilt - ParasolPoseData.FRONT) / (float) ParasolPoseData.STEP);
		return MathHelper.clamp(ParasolPoseData.FRONT + steps * ParasolPoseData.STEP, ParasolPoseData.FRONT, ParasolPoseData.BACK);
	}

	private static float[] row(LivingEntity entity) {
		return ParasolPoseData.ROWS[tilt(openStack(entity)) - ParasolPoseData.FRONT];
	}

	/** The hitbox height under the canopy, blocks. */
	public static float canopyHeight(LivingEntity entity) {
		return row(entity)[ParasolPoseData.HITBOX];
	}

	public static EntitySize canopyDimensions(LivingEntity entity) {
		float height = canopyHeight(entity);
		return EntitySize.scalable(0.6f, height);
	}

	// ---- Projectiles ----

	private static void deflectAll(ServerWorld level) {
		for (ServerPlayerEntity player : level.players()) {
			if (canopy(player) && !player.isSpectator()) {
				deflect(level, player);
			}
		}
	}

	/**
	 * The canopy as a disc at its rim, in the world: {centre, outward facing}. A shot from outside that gets
	 * under the canopy has to cross this disc.
	 */
	public static Vector3d[] disc(LivingEntity entity) {
		float[] row = row(entity);
		int d = ParasolPoseData.DISC;
		float yaw = entity.yBodyRot * ((float) (Math.PI / 180.0));
		Vector3d forward = new Vector3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
		Vector3d right = new Vector3d(-MathHelper.cos(yaw), 0, -MathHelper.sin(yaw));
		Vector3d up = new Vector3d(0, 1, 0);
		Vector3d centre = entity.position().add(forward.scale(row[d])).add(right.scale(row[d + 1])).add(up.scale(row[d + 2]));
		Vector3d normal = forward.scale(row[d + 3]).add(right.scale(row[d + 4])).add(up.scale(row[d + 5])).normalize();
		return new Vector3d[] {centre, normal};
	}

	private static void deflect(ServerWorld level, ServerPlayerEntity player) {
		Vector3d[] disc = disc(player);
		Vector3d centre = disc[0];
		Vector3d normal = disc[1];
		for (ProjectileEntity projectile : level.getEntitiesOfClass(ProjectileEntity.class, player.getBoundingBox().inflate(SCAN),
				p -> p.getOwner() != player && !p.removed)) {
			Vector3d motion = projectile.getDeltaMovement();
			if (motion.lengthSqr() < 1.0E-4) {
				continue;
			}
			Vector3d from = projectile.position();
			double before = normal.dot(from.subtract(centre));
			double after = normal.dot(from.add(motion).subtract(centre));
			// Only from the outside of the canopy, through it: never from underneath.
			if (before <= 0 || after > 0) {
				continue;
			}
			Vector3d hit = from.add(motion.scale(before / (before - after)));
			if (hit.distanceTo(centre) > ParasolPoseData.RADIUS) {
				continue;
			}
			Vector3d bounced = motion.subtract(normal.scale(2 * motion.dot(normal))).scale(BOUNCE);
			projectile.setPos(hit.x + normal.x * 0.15, hit.y + normal.y * 0.15, hit.z + normal.z * 0.15);
			projectile.setDeltaMovement(bounced);
			projectile.hasImpulse = true;
			ItemStack stack = openStack(player);
			stack.hurtAndBreak(1, player, broken -> broken.broadcastBreakEvent(broken.getUsedItemHand()));
			level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.SHIELD_BLOCK, SoundCategory.PLAYERS, 0.8f,
					1.2f + level.random.nextFloat() * 0.3f);
		}
	}

	// ---- Melee ----

	/** Hit by something swinging at you, not shooting. */
	private static boolean isMelee(DamageSource source) {
		return source.getDirectEntity() instanceof LivingEntity && source.getDirectEntity() == source.getEntity()
				&& !source.isProjectile() && !source.isExplosion();
	}

	/** Snaps the parasol shut. The client sees the cooldown and lets go of use too. */
	public static void fold(PlayerEntity player) {
		player.getCooldowns().addCooldown(ITEM, FOLD_COOLDOWN);
		player.stopUsingItem();
		player.level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER,
				SoundCategory.PLAYERS, 1.0f, 1.4f);
	}
}
