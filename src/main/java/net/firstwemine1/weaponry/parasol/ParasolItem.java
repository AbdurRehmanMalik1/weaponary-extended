package net.firstwemine1.weaponry.parasol;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.item.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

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
	public static final List<String> DESCRIPTION = List.of(
			"Canopy (hold use): duck under it. Arrows and other projectiles that meet it bounce off, 1 durability each.",
			"Tilt (scroll while open): tip it forward to cover your front, or back over your shoulders to cover your back.",
			"Folded: melee goes straight through. A melee hit snaps it shut for 1.5 s.",
			"Drift (hold use while falling): fall slowly, and land without fall damage.");

	public ParasolItem(Properties properties) {
		super(properties.durability(DURABILITY).attributes(ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, DAMAGE - 1.0f,
						AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, ATTACK_SPEED - 4.0f,
						AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.build()));
	}

	public static String tooltipKey(int line) {
		return "tooltip." + Weaponry.MOD_ID + "." + ID + "." + line;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isPassenger() || player.isFallFlying() || player.isInWater()) {
			return InteractionResultHolder.pass(stack);
		}
		stack.set(ModComponents.PARASOL_TILT, ParasolPoseData.DEFAULT);
		player.startUsingItem(hand);
		if (!level.isClientSide) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), Parasol.OPEN_SOUND, SoundSource.PLAYERS,
					1.0f, 0.95f + level.random.nextFloat() * 0.1f);
		}
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.NONE;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return 72000;
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
		// Drift wears the parasol: 1 durability per second of falling under it.
		if (!level.isClientSide && Parasol.drifting(entity) && (getUseDuration(stack, entity) - remaining) % 20 == 19) {
			stack.hurtAndBreak(1, entity, entity.getUsedItemHand() == InteractionHand.MAIN_HAND
					? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		}
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		return true;
	}

	@Override
	public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
	}

	@Override
	public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
		return repair.is(Items.PAPER);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		for (int i = 0; i < DESCRIPTION.size(); i++) {
			lines.add(Component.translatable(tooltipKey(i)).withStyle(ChatFormatting.GRAY));
		}
	}
}
