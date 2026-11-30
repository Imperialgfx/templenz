package nz.temple.client.hud;

import nz.temple.anim.Spring;

import java.util.List;

interface HudWidget {
	String id();

	String title();

	default void update(HudContext f) {
	}

	default void springs(List<Spring> out) {
	}

	default void settled() {
	}

	default boolean wanted(HudContext f) {
		return true;
	}

	default boolean needsPlayer() {
		return true;
	}

	void draw(HudContext f);
}
