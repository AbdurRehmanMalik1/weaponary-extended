package net.firstwemine1.weaponry.item;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.world.World;
import net.minecraft.block.Block;
import javax.annotation.Nullable;

/**
 * The item of a placed piece of Hold the Line kit (pavise, barricade, cheval de frise): a plain block item with
 * ability lines in its tooltip ({@code tooltip.weaponry.<id>.<line>}).
 */
public class KitBlockItem extends BlockItem {
	private final String id;
	private final List<String> description;

	public KitBlockItem(Block block, Properties properties, String id, List<String> description) {
		super(block, properties);
		this.id = id;
		this.description = description;
	}

	public List<String> description() {
		return description;
	}

	public String tooltipKey(int line) {
		return "tooltip." + Weaponry.MOD_ID + "." + id + "." + line;
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable World level, List<ITextComponent> lines, ITooltipFlag flag) {
		for (int i = 0; i < description.size(); i++) {
			lines.add(new net.minecraft.util.text.TranslationTextComponent(tooltipKey(i)).withStyle(TextFormatting.GRAY));
		}
	}
}
