package net.firstwemine1.weaponry.parasol;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.ModComponents;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.inventory.EquipmentSlotType;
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

/**
 * The parasol ({@code weaponry:parasol}): a weak bludgeon you hold open over yourself. On the ground it's a
 * canopy you duck under (see {@link Parasol}); while falling it slows the fall. One version, no material tiers.
 */
public class ParasolItem extends Item {
	public static final String ID = "parasol";
	/** Item model property: 1 while this parasol is open, so it shows the open sprite. */
	public static final ResourceLocation OPEN_ID = Weaponry.id("open");
	public static final int DURABILITY = 250;
	private static final float DAMAGE = 3.0f;
	private static final float ATTACK_SPEED = 1.6f;
	/** Tooltip lines, each starting with the ability's name. */
	public static final List<String> DESCRIPTION = com.google.common.collect.ImmutableList.of(
			"Canopy (hold use): duck under it. Arrows and other projectiles that meet it bounce off, 1 durability each.",
			"Tilt (scroll while open): tip it forward to cover your front, or back over your shoulders to cover your back.",
			"Folded: melee goes straight through. A melee hit snaps it shut for 1.5 s.",
			"Drift (hold use while falling): fall slowly, and land without fall damage.");

	public ParasolItem(Properties properties) {
		super(properties.durability(DURABILITY));
		attributes = com.google.common.collect.ImmutableMultimap.of(
				Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", DAMAGE - 1.0f, AttributeModifier.Operation.ADDITION),
				Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", ATTACK_SPEED - 4.0f, AttributeModifier.Operation.ADDITION));
	}

	private final com.google.common.collect.Multimap<net.minecraft.entity.ai.attributes.Attribute, AttributeModifier> attributes;

	@Override
	public com.google.common.collect.Multimap<net.minecraft.entity.ai.attributes.Attribute, AttributeModifier> getDefaultAttributeModifiers(net.minecraft.inventory.EquipmentSlotType slot) {
		return slot == net.minecraft.inventory.EquipmentSlotType.MAINHAND ? attributes : super.getDefaultAttributeModifiers(slot);
	}

	public static String tooltipKey(int line) {
		return "tooltip." + Weaponry.MOD_ID + "." + ID + "." + line;
	}

	@Override
	public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isPassenger() || player.isFallFlying() || player.isInWater()) {
			return ActionResult.pass(stack);
		}
		ModComponents.set(stack, ModComponents.PARASOL_TILT, ParasolPoseData.DEFAULT);
		player.startUsingItem(hand);
		if (!level.isClientSide) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), Parasol.OPEN_SOUND, SoundCategory.PLAYERS,
					1.0f, 0.95f + level.random.nextFloat() * 0.1f);
		}
		return ActionResult.consume(stack);
	}

	@Override
	public UseAction getUseAnimation(ItemStack stack) {
		return UseAction.NONE;
	}

	@Override
	public int getUseDuration(ItemStack stack) {
		return 72000;
	}

	@Override
	public void onUseTick(World level, LivingEntity entity, ItemStack stack, int remaining) {
		// Drift wears the parasol: 1 durability per second of falling under it.
		if (!level.isClientSide && Parasol.drifting(entity) && (getUseDuration(stack) - remaining) % 20 == 19) {
			stack.hurtAndBreak(1, entity, broken -> broken.broadcastBreakEvent(broken.getUsedItemHand()));
		}
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		stack.hurtAndBreak(1, attacker, broken -> broken.broadcastBreakEvent(EquipmentSlotType.MAINHAND));
		return true;
	}

	@Override
	public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
		return (repair.getItem() == Items.PAPER);
	}

	@Override
	public void appendHoverText(ItemStack stack, @javax.annotation.Nullable World level, List<ITextComponent> lines, ITooltipFlag flag) {
		for (int i = 0; i < DESCRIPTION.size(); i++) {
			lines.add(new net.minecraft.util.text.TranslationTextComponent(tooltipKey(i)).withStyle(TextFormatting.GRAY));
		}
	}
}
