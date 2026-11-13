package net.firstwemine1.weaponry.ability;

import com.google.common.collect.ImmutableList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.firstwemine1.weaponry.combat.AttackContext;
import net.firstwemine1.weaponry.item.WeaponAbility;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Combo: each full-charge hit landed within 1 s of the previous one adds +0.5 damage to the next,
 * up to +2 (four stacks). Any target counts. A weak hit, or 1 s without a full-charge hit, resets it.
 * Gold scales the bonus per stack.
 */
public class GauntletsAbility implements WeaponAbility {
	static final float BONUS_PER_STACK = 0.5f;
	static final int MAX_STACKS = 4;
	/** Ticks a combo survives after a full-charge hit. */
	static final int WINDOW = 20;

	private static final class Combo {
		final int stacks;
		final long lastHit;

		Combo(int stacks, long lastHit) {
			this.stacks = stacks;
			this.lastHit = lastHit;
		}
	}

	private static final Map<LivingEntity, Combo> COMBOS = new WeakHashMap<>();

	@Override
	public List<String> description() {
		return ImmutableList.of("Combo: each full-charge hit within 1 s of the last adds +0.5 damage, up to +2");
	}

	@Override
	public float attackDamageBonus(WeaponItem weapon, LivingEntity attacker, Entity target, float damage) {
		if (attacker.level.isClientSide() || !AttackContext.fullCharge(attacker)) {
			return 0;
		}
		return stacks(attacker) * BONUS_PER_STACK * weapon.abilityStrength();
	}

	@Override
	public void onHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (!AttackContext.fullCharge(attacker)) {
			COMBOS.remove(attacker);
			return;
		}
		int next = Math.min(stacks(attacker) + 1, MAX_STACKS);
		COMBOS.put(attacker, new Combo(next, attacker.level.getGameTime()));
	}

	/** Live stacks: 0 once the window since the last full-charge hit has passed. */
	static int stacks(LivingEntity attacker) {
		Combo combo = COMBOS.get(attacker);
		if (combo == null || attacker.level.getGameTime() - combo.lastHit > WINDOW) {
			return 0;
		}
		return combo.stacks;
	}
}
