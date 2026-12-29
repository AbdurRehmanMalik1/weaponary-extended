package net.firstwemine1.weaponry.enchantment;

import com.mojang.serialization.MapCodec;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.phys.Vec3;

/** {@code weaponry:heal}: gives back {@code amount} health (half-hearts). */
public record HealEnchantmentEffect(LevelBasedValue amount) implements EnchantmentEntityEffect {
	public static final MapCodec<HealEnchantmentEffect> CODEC = LevelBasedValue.CODEC.fieldOf("amount")
			.xmap(HealEnchantmentEffect::new, HealEnchantmentEffect::amount);

	@Override
	public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 origin) {
		if (entity instanceof LivingEntity living) {
			living.heal(amount.calculate(enchantmentLevel));
		}
	}

	@Override
	public MapCodec<HealEnchantmentEffect> codec() {
		return CODEC;
	}
}
