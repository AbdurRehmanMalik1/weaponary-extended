package net.firstwemine1.weaponry.enchantment;

import com.mojang.serialization.MapCodec;

import net.firstwemine1.weaponry.effect.BleedEffect;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.phys.Vec3;

/** {@code weaponry:bleed}: one stack of Bleed for {@code duration} seconds. More stacks take a weapon that causes Bleed itself. */
public record BleedEnchantmentEffect(LevelBasedValue duration) implements EnchantmentEntityEffect {
	public static final MapCodec<BleedEnchantmentEffect> CODEC = LevelBasedValue.CODEC.fieldOf("duration")
			.xmap(BleedEnchantmentEffect::new, BleedEnchantmentEffect::duration);

	@Override
	public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 origin) {
		if (entity instanceof LivingEntity target) {
			BleedEffect.applySingle(target, item.owner(), Math.round(duration.calculate(enchantmentLevel) * 20));
		}
	}

	@Override
	public MapCodec<BleedEnchantmentEffect> codec() {
		return CODEC;
	}
}
