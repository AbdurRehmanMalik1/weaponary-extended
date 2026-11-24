package net.firstwemine1.weaponry.blowgun;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.ModComponents;
import org.jetbrains.annotations.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The blowgun ({@code weaponry:blowgun}): a bamboo tube. Raise it to your lips (hold use) and let go to shoot a
 * dart from your inventory out of the far end. Silent, no crits.
 */
public class BlowgunItem extends Item {
	public static final String ID = "blowgun";
	public static final int DURABILITY = 200;
	/** Puff: the shortest breath that shoots, ticks. */
	public static final int DRAW_TICKS = 8;
	/** Long Breath: holding this long gives the full extra speed, ticks. */
	public static final int LONG_BREATH_TICKS = 24;
	public static final float SPEED = 2.0f;
	public static final float LONG_BREATH_SPEED = 2.6f;
	private static final float INACCURACY = 0.5f;
	private static final float SHOT_VOLUME = 0.6f;
	/** The tube runs this far out from the mouth (20 model pixels), blocks. */
	public static final double TUBE_LENGTH = 20 * 0.9375 / 16;
	/** The mouth, below the eyes (2 model pixels), blocks. */
	public static final double MOUTH_DROP = 2 * 0.9375 / 16;
	public static final List<String> DESCRIPTION = com.google.common.collect.ImmutableList.of(
			"Puff (hold use, release): raise it to your lips and blow a dart from your inventory. 2 damage, never crits",
			"Long Breath: hold longer, up to 1.2 s, to blow it faster and further. Same damage",
			"Hush: only a soft puff, and no trail. A mob that wasn't after you doesn't turn on you when hit from 8+ blocks",
			"Load (scroll while raised, or R): choose which of your darts it blows");
	public static final String LOADED_TOOLTIP_KEY = "tooltip." + Weaponry.MOD_ID + "." + ID + ".loaded";
	public static final String LOADED_MESSAGE_KEY = "message." + Weaponry.MOD_ID + "." + ID + ".loaded";
	public static final String NO_DARTS_MESSAGE_KEY = "message." + Weaponry.MOD_ID + "." + ID + ".no_darts";

	public BlowgunItem(Properties properties) {
		super(properties.durability(DURABILITY));
	}

	public static String tooltipKey(int line) {
		return "tooltip." + Weaponry.MOD_ID + "." + ID + "." + line;
	}

	/** The dart type this blowgun is loaded with, or null if none was chosen. */
	@Nullable
	public static DartType selected(ItemStack blowgun) {
		Integer ordinal = ModComponents.get(blowgun, ModComponents.SELECTED_DART);
		return ordinal == null || ordinal < 0 || ordinal >= DartType.values().length ? null : DartType.values()[ordinal];
	}

	/**
	 * The dart this blowgun blows next: the loaded type if the player has one, from the off hand, then the main
	 * hand, then the inventory. With none of the loaded type (or none chosen), the first dart found in that order.
	 */
	public static ItemStack findDart(Player player, ItemStack blowgun) {
		DartType loaded = selected(blowgun);
		if (loaded != null) {
			ItemStack dart = find(player, loaded);
			if (!dart.isEmpty()) {
				return dart;
			}
		}
		return find(player, null);
	}

	/** The first dart of {@code type} (any type if null): off hand, main hand, then inventory. */
	public static ItemStack find(Player player, @Nullable DartType type) {
		for (InteractionHand hand : new InteractionHand[] {InteractionHand.OFF_HAND, InteractionHand.MAIN_HAND}) {
			if (isDart(player.getItemInHand(hand), type)) {
				return player.getItemInHand(hand);
			}
		}
		for (ItemStack stack : player.inventory.items) {
			if (isDart(stack, type)) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	private static boolean isDart(ItemStack stack, @Nullable DartType type) {
		return stack.getItem() instanceof DartItem && (type == null || ((DartItem) stack.getItem()).type() == type);
	}

	/** How many darts of {@code type} the player carries, hands and inventory. */
	public static int count(Player player, DartType type) {
		return player.inventory.countItem(Blowgun.dart(type));
	}

	/**
	 * Loads the next ({@code step} +1) or previous (-1) dart type the player carries, in DartType order, wrapping
	 * round, and says which on the action bar. Server-side.
	 */
	public static void cycle(Player player, ItemStack blowgun, int step) {
		java.util.List<DartType> carried = new java.util.ArrayList<>();
		for (DartType type : DartType.values()) {
			if (count(player, type) > 0) {
				carried.add(type);
			}
		}
		if (carried.isEmpty()) {
			player.displayClientMessage(new net.minecraft.network.chat.TranslatableComponent(NO_DARTS_MESSAGE_KEY), true);
			return;
		}
		ItemStack current = findDart(player, blowgun);
		DartType now = current.getItem() instanceof DartItem ? ((DartItem) current.getItem()).type() : carried.get(0);
		int at = carried.indexOf(now);
		DartType next = carried.get(Math.floorMod(at + Integer.signum(step), carried.size()));
		ModComponents.set(blowgun, ModComponents.SELECTED_DART, next.ordinal());
		player.displayClientMessage(new net.minecraft.network.chat.TranslatableComponent(LOADED_MESSAGE_KEY, Blowgun.dart(next).getDescription(), count(player, next)), true);
	}

	/** Where the dart leaves the tube: the far end, straight out from the mouth along the view. */
	public static Vec3 muzzle(LivingEntity shooter) {
		return shooter.getEyePosition(1.0f).add(0, -MOUTH_DROP, 0).add(shooter.getLookAngle().scale(TUBE_LENGTH));
	}

	/** The dart's speed after holding use this many ticks, or 0 if that's too short to shoot. */
	public static float speed(int heldTicks) {
		if (heldTicks < DRAW_TICKS) {
			return 0;
		}
		float breath = Mth.clamp((heldTicks - DRAW_TICKS) / (float) (LONG_BREATH_TICKS - DRAW_TICKS), 0, 1);
		return Mth.lerp(breath, SPEED, LONG_BREATH_SPEED);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (findDart(player, stack).isEmpty() && !player.abilities.instabuild) {
			return InteractionResultHolder.fail(stack);
		}
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.NONE;
	}

	@Override
	public int getUseDuration(ItemStack stack) {
		return 72000;
	}

	@Override
	public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
		if (!(entity instanceof Player)) {
			return;
		}
		Player player = (Player) entity;
		float speed = speed(getUseDuration(stack) - timeLeft);
		if (speed <= 0) {
			return;
		}
		boolean creative = player.abilities.instabuild;
		ItemStack ammo = findDart(player, stack);
		if (ammo.isEmpty()) {
			if (!creative) {
				return;
			}
			ammo = new ItemStack(Blowgun.dart(DartType.BAMBOO));
		}
		if (!level.isClientSide) {
			Dart dart = new Dart(level, player, net.minecraft.Util.make(ammo.copy(), one -> one.setCount(1)), stack);
			Vec3 muzzle = muzzle(player);
			dart.setPos(muzzle.x, muzzle.y, muzzle.z);
			dart.shootFromRotation(player, player.xRot, player.yRot, 0, speed, INACCURACY);
			if (creative) {
				dart.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
			}
			level.addFreshEntity(dart);
			// Hush: a soft puff, quieter than a bow.
			level.playSound(null, player.getX(), player.getY(), player.getZ(), Blowgun.SHOOT_SOUND, net.minecraft.sounds.SoundSource.PLAYERS,
					SHOT_VOLUME, 0.95f + level.random.nextFloat() * 0.15f);
			stack.hurtAndBreak(1, player, broken -> broken.broadcastBreakEvent(broken.getUsedItemHand()));
		}
		if (!creative) {
			ammo.shrink(1);
		}
	}

	@Override
	public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
		return (repair.getItem() == Items.BAMBOO);
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> lines, TooltipFlag flag) {
		DartType loaded = selected(stack);
		if (loaded != null) {
			net.firstwemine1.weaponry.client.TooltipLines.add(lines, new net.minecraft.network.chat.TranslatableComponent(LOADED_TOOLTIP_KEY, Blowgun.dart(loaded).getDescription()), ChatFormatting.BLUE);
		}
		for (int i = 0; i < DESCRIPTION.size(); i++) {
			net.firstwemine1.weaponry.client.TooltipLines.add(lines, new net.minecraft.network.chat.TranslatableComponent(tooltipKey(i)), ChatFormatting.GRAY);
		}
	}
}
