package net.firstwemine1.weaponry.enchantment;

import java.util.Set;

import com.mojang.serialization.MapCodec;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

/**
 * {@code weaponry:killing_blow}: this hit killed the target. Sweeps also run over bodies that are still falling
 * over; {@code deathTime} tells those from a kill made this tick.
 */
public record KillingBlowCondition() implements LootItemCondition {
	public static final MapCodec<KillingBlowCondition> CODEC = MapCodec.unit(new KillingBlowCondition());

	@Override
	public LootItemConditionType getType() {
		return ModEnchantments.KILLING_BLOW;
	}

	@Override
	public Set<LootContextParam<?>> getReferencedContextParams() {
		return Set.of(LootContextParams.THIS_ENTITY);
	}

	@Override
	public boolean test(LootContext context) {
		return context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof LivingEntity target
				&& !(target instanceof ArmorStand) && target.isDeadOrDying() && target.deathTime == 0;
	}
}
