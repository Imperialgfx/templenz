package nz.temple.client.compat;

import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;

public final class Screens {
	private Screens() {
	}

	public static OptionsScreen options(Screen parent, Options options, boolean inWorld) {
		//? if >=26.3 {
		/*return new OptionsScreen(parent, options);
		*///?} else if >=26 {
		return new OptionsScreen(parent, options, inWorld);
		//?} else {
		/*return new OptionsScreen(parent, options);
		*///?}
	}
}
