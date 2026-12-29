package net.firstwemine1.weaponry.enchantment;

import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

/** {@code weaponry:health_below}: the target has less than {@code fraction} (0-1) of its maximum health. */
public record HealthBelowCondition(float fraction) implements LootItemCondition {
	public static final MapCodec<HealthBelowCondition> CODEC = Codec.floatRange(0, 1).fieldOf("fraction")
			.xmap(HealthBelowCondition::new, HealthBelowCondition::fraction);

	@Override
	public LootItemConditionType getType() {
		return ModEnchantments.HEALTH_BELOW;
	}

	@Override
	public Set<LootContextParam<?>> getReferencedContextParams() {
		return Set.of(LootContextParams.THIS_ENTITY);
	}

	@Override
	public boolean test(LootContext context) {
		return context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof LivingEntity target
				&& target.getHealth() < target.getMaxHealth() * fraction;
	}
}
