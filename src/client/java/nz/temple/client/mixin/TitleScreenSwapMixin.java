package nz.temple.client.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import nz.temple.client.TempleNzClient;
import nz.temple.client.gui.TempleTitleScreen;
import nz.temple.client.modules.client.MenuModule;

//? if >=26 {
@Mixin(Gui.class)
//?} else {
/*
@Mixin(net.minecraft.client.Minecraft.class)
*///?}
public abstract class TitleScreenSwapMixin {
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen temple$swapTitle(Screen screen) {
		if (screen != null && screen.getClass() == TitleScreen.class && MenuModule.templeTitle()) {
			return new TempleTitleScreen();
		}
		if (screen instanceof TempleTitleScreen && TempleNzClient.modules() != null && !MenuModule.templeTitle()) {
			return new TitleScreen();
		}
		if (screen != null && screen.getClass() == net.minecraft.client.gui.screens.options.OptionsScreen.class && MenuModule.themedSettings()) {
			net.minecraft.client.gui.screens.options.OptionsScreen options = (net.minecraft.client.gui.screens.options.OptionsScreen) screen;
			//? if >=26 {
			Screen parent = options.getLastScreen();
			//?} else {
			/*Screen parent = ((LegacyOptionsScreenAccessor) options).templenz$lastScreen();
			*///?}
			return new nz.temple.client.gui.TempleOptionsScreen(parent,
					net.minecraft.client.Minecraft.getInstance().level != null);
		}
		return screen;
	}
}
