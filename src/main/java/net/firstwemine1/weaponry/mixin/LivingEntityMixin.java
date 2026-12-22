package net.firstwemine1.weaponry.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.firstwemine1.weaponry.ability.PikeAbility;
import net.firstwemine1.weaponry.ability.SabreAbility;
import net.firstwemine1.weaponry.bow.HorseBowAbility;
import net.firstwemine1.weaponry.entity.RopeDart;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Weapon effects on the entity being hit: the sabre parry, the rope dart's PvP break, some weapons hit through a raised shield
 * (flail), and some wear armor faster (morning star). Horse bow arrows knock back half as far. Shield
 * breaking is in {@code PlayerMixin.blockUsingShield} in this version.
 */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	/** Set at the start of {@code hurt} when this hit gets past the shield, read by the block check. */
	@Unique
	private boolean weaponry$throughShield;

	/** Private in this version. */
	@Shadow
	private boolean isDamageSourceBlocked(DamageSource source) {
		throw new AssertionError();
	}

	/**
	 * The parasol fold, the buckler deflect, the sabre parry, the stiletto catch and the rope dart's PvP break, run where later Fabric API versions fire
	 * {@code ALLOW_DAMAGE} (in the same order: a parried hit doesn't reach the rope dart).
	 */
	@Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
	private void weaponry$parry(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self.level.isClientSide()) {
			return;
		}
		net.firstwemine1.weaponry.parasol.Parasol.onDamage(self, source);
		if (!net.firstwemine1.weaponry.buckler.Buckler.allowDamage(self, source, amount)) {
			cir.setReturnValue(false);
			return;
		}
		if (!SabreAbility.allowDamage(self, source, amount)) {
			cir.setReturnValue(false);
			return;
		}
		if (!net.firstwemine1.weaponry.ability.StilettoAbility.allowDamage(self, source, amount)) {
			cir.setReturnValue(false);
			return;
		}
		RopeDart.onDamage(self, source, amount);
	}

	/** Over the shield: a hit the shield would block deals part of its damage instead of none. */
	@ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
	private float weaponry$passShield(float amount, DamageSource source, float originalAmount) {
		LivingEntity self = (LivingEntity) (Object) this;
		weaponry$throughShield = false;
		LivingEntity attacker = weaponry$meleeAttacker(source);
		if (attacker == null || amount <= 0 || !isDamageSourceBlocked(source)) {
			return amount;
		}
		float pass = Math.min(1, WeaponItem.abilityOf(attacker.getMainHandItem()).shieldPassThrough(attacker));
		if (pass <= 0) {
			return amount;
		}
		weaponry$throughShield = true;
		return amount * pass;
	}

	@WrapOperation(method = "hurt", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;isDamageSourceBlocked(Lnet/minecraft/world/damagesource/DamageSource;)Z"))
	private boolean weaponry$unblocked(LivingEntity self, DamageSource source, Operation<Boolean> original) {
		if (weaponry$throughShield) {
			weaponry$throughShield = false;
			self.level.playSound(null, self.getX(), self.getY(), self.getZ(),
					SoundEvents.CHAIN_HIT, self.getSoundSource(), 1.0f, 0.8f);
			return false;
		}
		return original.call(self, source);
	}

	/** Armor wear: the hit costs the target's armor more durability. Only players' armor wears in vanilla. */
	@WrapOperation(method = "getDamageAfterArmorAbsorb", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;hurtArmor(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
	private void weaponry$armorWear(LivingEntity self, DamageSource source, float damage, Operation<Void> original) {
		LivingEntity attacker = weaponry$meleeAttacker(source);
		Item held = attacker != null ? attacker.getMainHandItem().getItem() : null;
		float wear = held instanceof WeaponItem
				? ((WeaponItem) held).type().ability().armorWearMultiplier(((WeaponItem) held).material())
				: 1;
		original.call(self, source, damage * wear);
	}

	/** Light Arrows: a horse bow's arrow knocks its target back half as far. */
	@ModifyArg(method = "hurt", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;knockback(FDD)V"), index = 0)
	private float weaponry$lightArrow(float strength, @Local(argsOnly = true) DamageSource source) {
		return HorseBowAbility.isLight(source.getDirectEntity()) ? strength * 0.5f : strength;
	}

	/**
	 * The attacker of a plain melee hit (no projectiles, thorns or sweeps), or {@code null}. There are no
	 * damage types yet: melee hits are the "player" and "mob" sources.
	 */
	@Unique
	private static LivingEntity weaponry$meleeAttacker(DamageSource source) {
		if (("player".equals(source.getMsgId()) || "mob".equals(source.getMsgId()))
				&& source.getEntity() instanceof LivingEntity && source.getDirectEntity() == source.getEntity()) {
			return (LivingEntity) source.getEntity();
		}
		return null;
	}

	/** A braced pike-wielder can't jump. Runs on the client too: the brace modifier is synced with the attribute. */
	@Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
	private void weaponry$bracedNoJump(CallbackInfo ci) {
		if ((Object) this instanceof Player && PikeAbility.isBraced((Player) (Object) this)) {
			ci.cancel();
		}
	}
}
