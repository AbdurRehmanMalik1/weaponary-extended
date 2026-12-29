package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.enchantment.ModEnchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Runs the mod's enchantments for a mob that hits with an enchanted weapon. See {@link ModEnchantments}. */
@Mixin(MobEntity.class)
abstract class EnchantedMobAttackMixin {
	/** Executioner, added to the hit's damage (the first float) once vanilla's enchantments are in it. */
	@ModifyVariable(method = "doHurtTarget", ordinal = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/enchantment/EnchantmentHelper;getFireAspect(Lnet/minecraft/entity/LivingEntity;)I"))
	private float weaponry$executioner(float damage, Entity target) {
		return damage + ModEnchantments.damageBonus(((MobEntity) (Object) this).getMainHandItem(), target);
	}

	@Inject(method = "doHurtTarget", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/entity/MobEntity;doEnchantDamageEffects(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/entity/Entity;)V"))
	private void weaponry$afterHit(Entity target, CallbackInfoReturnable<Boolean> cir) {
		MobEntity self = (MobEntity) (Object) this;
		ModEnchantments.afterHit(self.getMainHandItem(), self, target);
	}
}
