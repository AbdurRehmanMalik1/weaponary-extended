package net.firstwemine1.weaponry.blowgun;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A blowgun dart ({@code weaponry:<type>_dart}). Stacks to 16. */
public class DartItem extends Item {
	private final DartType type;

	public DartItem(DartType type, Properties properties) {
		super(properties);
		this.type = type;
	}

	public DartType type() {
		return type;
	}

	public static String tooltipKey(DartType type) {
		return "tooltip." + Weaponry.MOD_ID + "." + type.id();
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> lines, TooltipFlag flag) {
		net.firstwemine1.weaponry.client.TooltipLines.add(lines, new net.minecraft.network.chat.TranslatableComponent(tooltipKey(type)), ChatFormatting.GRAY);
	}
}
