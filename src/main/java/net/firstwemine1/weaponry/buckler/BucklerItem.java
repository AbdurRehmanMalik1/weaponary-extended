package net.firstwemine1.weaponry.buckler;

import java.util.Arrays;
import java.util.List;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.entity.ai.attributes.Attribute;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.UseAction;
import net.minecraft.world.World;
import javax.annotation.Nullable;

/**
 * The buckler ({@code weaponry:buckler}): a small iron shield for quick parries. Use raises it for
 * {@link Buckler#DEFLECT_TICKS}; while it's up, {@link Buckler#allowDamage} turns aside frontal hits.
 */
public class BucklerItem extends Item {
	public static final int DURABILITY = 200;
	public static final float DAMAGE = 2.0f;
	public static final float ATTACK_SPEED = 1.6f;
	public static final List<String> DESCRIPTION = Arrays.asList(
			"Deflect (use): raise it for 0.4 s. A melee hit from the front is cancelled, and the attacker is knocked back and dazed for 2 s. Arrows and other projectiles from the front bounce off. 1 durability per catch, 1 s cooldown.",
			"Knocked Aside: an axe or Shield Breaker hit gets through in full and puts the buckler on a 5 s cooldown.",
			"Light: you aren't slowed while it's raised.");

	public BucklerItem(Properties properties) {
		super(properties.durability(DURABILITY));
		attributes = ImmutableMultimap.of(
				Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", DAMAGE - 1.0f,
						AttributeModifier.Operation.ADDITION),
				Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", ATTACK_SPEED - 4.0f,
						AttributeModifier.Operation.ADDITION));
	}

	private final Multimap<Attribute, AttributeModifier> attributes;

	@Override
	public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlotType slot) {
		return slot == EquipmentSlotType.MAINHAND ? attributes : super.getDefaultAttributeModifiers(slot);
	}

	public static String tooltipKey(int line) {
		return "tooltip." + Weaponry.MOD_ID + "." + Buckler.ID + "." + line;
	}

	@Override
	public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
		player.startUsingItem(hand);
		return ActionResult.consume(player.getItemInHand(hand));
	}

	@Override
	public UseAction getUseAnimation(ItemStack stack) {
		return UseAction.BLOCK;
	}

	@Override
	public int getUseDuration(ItemStack stack) {
		return Buckler.DEFLECT_TICKS;
	}

	@Override
	public void releaseUsing(ItemStack stack, World level, LivingEntity user, int remainingTicks) {
		Buckler.endDeflect(user);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, World level, LivingEntity user) {
		Buckler.endDeflect(user);
		return stack;
	}

	@Override
	public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
		return repair.getItem() == Items.IRON_INGOT;
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable World level, List<ITextComponent> lines, ITooltipFlag flag) {
		for (int i = 0; i < DESCRIPTION.size(); i++) {
			lines.add(new net.minecraft.util.text.TranslationTextComponent(tooltipKey(i)).withStyle(TextFormatting.GRAY));
		}
	}
}
