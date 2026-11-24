package net.firstwemine1.weaponry.blowgun;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.client.util.ITooltipFlag;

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
	public void appendHoverText(ItemStack stack, @javax.annotation.Nullable World level, List<ITextComponent> lines, ITooltipFlag flag) {
		lines.add(new net.minecraft.util.text.TranslationTextComponent(tooltipKey(type)).withStyle(TextFormatting.GRAY));
	}
}
