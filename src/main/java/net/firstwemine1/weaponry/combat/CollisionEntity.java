package net.firstwemine1.weaponry.combat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

/**
 * The entity a collision check is for. Later versions keep it in EntityCollisionContext; here
 * EntityCollisionContextMixin records it.
 */
public interface CollisionEntity {
	@Nullable
	Entity weaponry$entity();

	/** The entity {@code context} was made for, or null (no entity, or an empty context). */
	@Nullable
	static Entity of(CollisionContext context) {
		return context instanceof CollisionEntity ? ((CollisionEntity) context).weaponry$entity() : null;
	}
}
