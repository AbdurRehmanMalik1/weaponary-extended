package net.firstwemine1.weaponry.buckler;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

/**
 * The buckler ({@code weaponry:buckler}): a small iron shield for quick parries. Use raises it for
 * {@link Buckler#DEFLECT_TICKS}; while it's up, {@link Buckler#allowDamage} turns aside frontal hits.
 */
public class BucklerItem extends Item {
	public static final int DURABILITY = 200;
	public static final float DAMAGE = 2.0f;
	public static final float ATTACK_SPEED = 1.6f;
	public static final List<String> DESCRIPTION = List.of(
			"Deflect (use): raise it for 0.4 s. A melee hit from the front is cancelled, and the attacker is knocked back and dazed for 2 s. Arrows and other projectiles from the front bounce off. 1 durability per catch, 1 s cooldown.",
			"Knocked Aside: an axe or Shield Breaker hit gets through in full and puts the buckler on a 5 s cooldown.",
			"Light: you aren't slowed while it's raised.");

	public BucklerItem(Properties properties) {
		super(properties.durability(DURABILITY).repairable(Items.IRON_INGOT)
				.component(net.minecraft.core.component.DataComponents.USE_EFFECTS, new net.minecraft.world.item.component.UseEffects(false, true, 1.0f))
				.attributes(ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, DAMAGE - 1.0f,
						AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, ATTACK_SPEED - 4.0f,
						AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.build()));
	}

	public static String tooltipKey(int line) {
		return "tooltip." + Weaponry.MOD_ID + "." + Buckler.ID + "." + line;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.BLOCK;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return Buckler.DEFLECT_TICKS;
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingTicks) {
		Buckler.endDeflect(user);
		return false;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		Buckler.endDeflect(user);
		return stack;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display,
			java.util.function.Consumer<Component> lines, TooltipFlag flag) {
		for (int i = 0; i < DESCRIPTION.size(); i++) {
			lines.accept(Component.translatable(tooltipKey(i)).withStyle(ChatFormatting.GRAY));
		}
	}
}
