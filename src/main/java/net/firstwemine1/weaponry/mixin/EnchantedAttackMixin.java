package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.combat.AttackContext;
import net.firstwemine1.weaponry.enchantment.ModEnchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs the mod's enchantments for a player's melee attack, with any weapon. See {@link ModEnchantments}. */
@Mixin(PlayerEntity.class)
abstract class EnchantedAttackMixin {
	/** The weapon as it was when it hit; it may break before its enchantments run. */
	@Unique
	private ItemStack weaponry$hitWith = ItemStack.EMPTY;

	/** Executioner joins the enchantment damage (the second float), before that is scaled by the attack charge. */
	@ModifyVariable(method = "attack", ordinal = 1, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/entity/player/PlayerEntity;getAttackStrengthScale(F)F"))
	private float weaponry$executioner(float enchantmentDamage, Entity target) {
		return enchantmentDamage + ModEnchantments.damageBonus(((PlayerEntity) (Object) this).getMainHandItem(), target);
	}

	@Inject(method = "attack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/item/ItemStack;hurtEnemy(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/entity/player/PlayerEntity;)V"))
	private void weaponry$beforeItemHit(Entity target, CallbackInfo ci) {
		weaponry$hitWith = ((PlayerEntity) (Object) this).getMainHandItem().copy();
	}

	/** After the weapon's own ability, so Serration never adds a stack to the Bleed that the weapon causes. */
	@Inject(method = "attack", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/item/ItemStack;hurtEnemy(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/entity/player/PlayerEntity;)V"))
	private void weaponry$afterItemHit(Entity target, CallbackInfo ci) {
		ModEnchantments.afterHit(weaponry$hitWith, (PlayerEntity) (Object) this, target);
		weaponry$hitWith = ItemStack.EMPTY;
	}

	/** Hits outside {@code attack} (a thrown weapon, the rapier's Thrust) have no charge and count as full ones. */
	@Inject(method = "attack", at = @At("RETURN"))
	private void weaponry$endAttack(Entity target, CallbackInfo ci) {
		AttackContext.end((PlayerEntity) (Object) this);
	}
}
