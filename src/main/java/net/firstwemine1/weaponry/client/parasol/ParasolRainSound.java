package net.firstwemine1.weaponry.client.parasol;

import net.firstwemine1.weaponry.parasol.Parasol;
import net.minecraft.client.audio.TickableSound;
import net.minecraft.client.audio.ISound;
import net.minecraft.util.SoundCategory;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Rain drumming on an open parasol: loops at the player while their parasol is open and rain falls on them,
 * fading in when it starts and out when the parasol closes or the rain stops.
 */
public class ParasolRainSound extends TickableSound {
	private static final float MAX_VOLUME = 1.0f;
	/** How loud vanilla's surrounding rain is while rain falls on your own open parasol (see LevelRendererMixin). */
	public static final float SURROUNDING_RAIN = 0.3f;
	/** Volume change per tick: about half a second to fade fully in or out. */
	private static final float FADE = 0.08f;

	private final PlayerEntity player;

	public ParasolRainSound(PlayerEntity player) {
		super(Parasol.RAIN_SOUND, SoundCategory.PLAYERS);
		this.player = player;
		this.looping = true;
		this.delay = 0;
		this.volume = 0.01f;
		follow();
	}

	/** Whether rain is falling on this player's open parasol right now. */
	public static boolean wanted(PlayerEntity player) {
		return Parasol.open(player) && player.level.isRainingAt(player.blockPosition().above(2));
	}

	@Override
	public void tick() {
		if (player.removed) {
			stop();
			return;
		}
		follow();
		if (wanted(player)) {
			volume = Math.min(MAX_VOLUME, volume + FADE);
		} else {
			volume -= FADE;
			if (volume <= 0) {
				stop();
			}
		}
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	private void follow() {
		x = player.getX();
		y = player.getY() + 1.5;
		z = player.getZ();
	}
}
