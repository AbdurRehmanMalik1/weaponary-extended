package net.firstwemine1.weaponry.caltrops;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** A handful of caltrops ({@code weaponry:caltrops}). Stacks to 16, no durability. */
public class CaltropsItem extends Item {
	/** Throw speed: lands about 8 blocks away thrown at 45 degrees, about 5 thrown level. */
	public static final float THROW_SPEED = 0.5f;
	private static final int COOLDOWN = 10;
	/** Using it on a spot this close (blocks, any direction) sets the patch down there instead of throwing it. */
	public static final int PLACE_REACH = 1;
	public static final List<String> DESCRIPTION = com.google.common.collect.ImmutableList.of(
			"Scatter (use): throw it about 8 blocks; it lands as a patch of spikes. Used on the ground right next to you, it's set down there instead. Sneak + use drops it at your feet.",
			"Spikes: anything walking through takes 2 damage every half second and moves at 40% speed. Mobs walk around them. A patch holds 4 caltrops and each hit uses one up.",
			"Tread Lightly: sneak to cross unhurt.",
			"Pick Up: break an untouched patch to get the caltrop back. A used one is ruined.");

	public CaltropsItem(Properties properties) {
		super(properties);
	}

	public static String tooltipKey(int line) {
		return "tooltip." + Weaponry.MOD_ID + "." + Caltrops.ID + "." + line;
	}

	/** Used on a block within {@link #PLACE_REACH} of the player: set the patch down there. Further away: thrown. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		BlockPos target = context.getClickedPos().relative(context.getClickedFace());
		if (player == null || player.isShiftKeyDown() || !near(player.blockPosition(), target)) {
			return InteractionResult.PASS;
		}
		Level level = context.getLevel();
		if (!Caltrops.canPlace(level, target)) {
			// Clicked the side of a block: the ground in front of it, if that's the spot.
			BlockPos ground = target.below();
			if (!near(player.blockPosition(), ground) || !Caltrops.canPlace(level, ground)) {
				return InteractionResult.PASS;
			}
			target = ground;
		}
		if (!level.isClientSide) {
			Caltrops.place(level, target);
		}
		player.getCooldowns().addCooldown(this, COOLDOWN);
		if (player == null || !player.abilities.instabuild) {
			context.getItemInHand().shrink(1);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	private static boolean near(BlockPos feet, BlockPos target) {
		return Math.abs(target.getX() - feet.getX()) <= PLACE_REACH && Math.abs(target.getY() - feet.getY()) <= PLACE_REACH
				&& Math.abs(target.getZ() - feet.getZ()) <= PLACE_REACH;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isShiftKeyDown()) {
			BlockPos feet = player.blockPosition();
			if (!Caltrops.canPlace(level, feet)) {
				return InteractionResultHolder.fail(stack);
			}
			if (!level.isClientSide) {
				Caltrops.place(level, feet);
			}
		} else {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS,
					0.5f, 0.6f + level.random.nextFloat() * 0.2f);
			if (!level.isClientSide) {
				ThrownCaltrops thrown = new ThrownCaltrops(level, player);
				thrown.setItem(net.minecraft.Util.make(stack.copy(), one -> one.setCount(1)));
				thrown.shootFromRotation(player, player.xRot, player.yRot, 0.0f, THROW_SPEED, 1.0f);
				level.addFreshEntity(thrown);
			}
		}
		player.getCooldowns().addCooldown(this, COOLDOWN);
		if (!player.abilities.instabuild) {
			stack.shrink(1);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> lines, TooltipFlag flag) {
		for (int i = 0; i < DESCRIPTION.size(); i++) {
			net.firstwemine1.weaponry.client.TooltipLines.add(lines, new net.minecraft.network.chat.TranslatableComponent(tooltipKey(i)), ChatFormatting.GRAY);
		}
	}
}
