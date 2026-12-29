package net.firstwemine1.weaponry.enchantment;

import java.util.Set;

import com.mojang.serialization.MapCodec;

import net.firstwemine1.weaponry.combat.AttackContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

/**
 * {@code weaponry:full_charge}: the attacker's hit was a full-charge one, whatever weapon it was made with. Thrown
 * weapons, ability hits and mobs' hits have no charge and always count.
 */
public record FullChargeCondition() implements LootItemCondition {
	public static final MapCodec<FullChargeCondition> CODEC = MapCodec.unit(new FullChargeCondition());

	@Override
	public LootItemConditionType getType() {
		return ModEnchantments.FULL_CHARGE;
	}

	@Override
	public Set<LootContextParam<?>> getReferencedContextParams() {
		return Set.of(LootContextParams.ATTACKING_ENTITY);
	}

	@Override
	public boolean test(LootContext context) {
		return context.getParamOrNull(LootContextParams.ATTACKING_ENTITY) instanceof LivingEntity attacker
				&& AttackContext.fullCharge(attacker);
	}
}
