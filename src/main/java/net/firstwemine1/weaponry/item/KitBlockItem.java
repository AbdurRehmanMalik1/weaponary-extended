package net.firstwemine1.weaponry.item;

import java.util.List;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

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
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
		for (int i = 0; i < description.size(); i++) {
			net.firstwemine1.weaponry.client.TooltipLines.add(lines, new net.minecraft.network.chat.TranslatableComponent(tooltipKey(i)), ChatFormatting.GRAY);
		}
	}
}
