package net.firstwemine1.weaponry.mixin;

import net.firstwemine1.weaponry.combat.CollisionEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Remembers which entity a collision context was made for, so a block can give an entity-dependent collision
 * shape: arrows pass through a barricade, mounts meet a taller cheval de frise. See {@link CollisionEntity}.
 */
@Mixin(EntityCollisionContext.class)
abstract class EntityCollisionContextMixin implements CollisionEntity {
	@Unique
	@Nullable
	private Entity weaponry$entity;

	@Inject(method = "<init>(Lnet/minecraft/world/entity/Entity;)V", at = @At("RETURN"))
	private void weaponry$remember(Entity entity, CallbackInfo ci) {
		weaponry$entity = entity;
	}

	@Override
	@Nullable
	public Entity weaponry$entity() {
		return weaponry$entity;
	}
}
