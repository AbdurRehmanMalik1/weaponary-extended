package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.enchantment.ModEnchantments;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Runs the mod's enchantments for a mob that hits with an enchanted weapon. See {@link ModEnchantments}. */
@Mixin(Mob.class)
abstract class EnchantedMobAttackMixin {
	/** Executioner, added to the hit's damage (the first float) once vanilla's enchantments are in it. */
	@ModifyVariable(method = "doHurtTarget", ordinal = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getFireAspect(Lnet/minecraft/world/entity/LivingEntity;)I"))
	private float weaponry$executioner(float damage, Entity target) {
		return damage + ModEnchantments.damageBonus(((Mob) (Object) this).getMainHandItem(), target);
	}

	@Inject(method = "doHurtTarget", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Mob;doEnchantDamageEffects(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;)V"))
	private void weaponry$afterHit(Entity target, CallbackInfoReturnable<Boolean> cir) {
		Mob self = (Mob) (Object) this;
		ModEnchantments.afterHit(self.getMainHandItem(), self, target);
	}
}
