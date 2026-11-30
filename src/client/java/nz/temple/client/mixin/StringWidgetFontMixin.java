package nz.temple.client.mixin;

import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import nz.temple.client.render.Fonts;

@Mixin(StringWidget.class)
public abstract class StringWidgetFontMixin {
	@Redirect(method = "visitLines", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/StringWidget;getMessage()Lnet/minecraft/network/chat/Component;"))
	private Component temple$interTitle(StringWidget widget) {
		return Fonts.widget(widget.getMessage(), true);
	}
}
