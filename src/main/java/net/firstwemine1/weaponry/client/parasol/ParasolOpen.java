package net.firstwemine1.weaponry.client.parasol;

import com.mojang.serialization.MapCodec;
import net.firstwemine1.weaponry.parasol.ParasolItem;
import net.firstwemine1.weaponry.parasol.Parasol;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperties;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The {@code weaponry:open} item model property: this parasol is the one held open. Judged by the hand in use, not
 * vanilla's {@code using_item} (which compares the exact stack and flickers when a durability update arrives).
 */
public record ParasolOpen() implements ConditionalItemModelProperty {
	public static final MapCodec<ParasolOpen> MAP_CODEC = MapCodec.unit(new ParasolOpen());

	/** Makes the property known to item model definitions. Safe to call more than once. */
	public static void register(net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent event) {
		event.register(ParasolItem.OPEN_ID, MAP_CODEC);
	}

	@Override
	public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed, ItemDisplayContext context) {
		return entity != null && Parasol.openIn(entity, stack);
	}

	@Override
	public MapCodec<ParasolOpen> type() {
		return MAP_CODEC;
	}
}
