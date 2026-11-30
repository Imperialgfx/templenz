package nz.temple.client.mixin;

import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import nz.temple.client.render.SwappedSink;
import nz.temple.ui.TextSwap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StringDecomposer.class)
public abstract class TextSpoofMixin {
	@Inject(method = "iterate(Ljava/lang/String;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
			at = @At("HEAD"), cancellable = true)
	private static void temple$iterate(String text, Style style, FormattedCharSink sink, CallbackInfoReturnable<Boolean> cir) {
		TextSwap swap = SwappedSink.wanted(text, sink);
		if (swap != null) {
			cir.setReturnValue(StringDecomposer.iterate(swap.text(), style, SwappedSink.forward(swap, sink)));
		}
	}

	@Inject(method = "iterateBackwards(Ljava/lang/String;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
			at = @At("HEAD"), cancellable = true)
	private static void temple$iterateBackwards(String text, Style style, FormattedCharSink sink, CallbackInfoReturnable<Boolean> cir) {
		TextSwap swap = SwappedSink.wanted(text, sink);
		if (swap != null) {
			cir.setReturnValue(StringDecomposer.iterateBackwards(swap.text(), style, SwappedSink.backward(swap, sink)));
		}
	}

	@Inject(method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
			at = @At("HEAD"), cancellable = true)
	private static void temple$iterateFormatted(String text, int offset, Style currentStyle, Style resetStyle, FormattedCharSink sink,
			CallbackInfoReturnable<Boolean> cir) {
		TextSwap swap = SwappedSink.wanted(text, sink);
		if (swap != null) {
			cir.setReturnValue(StringDecomposer.iterateFormatted(swap.text(), swap.toText(offset), currentStyle, resetStyle,
					SwappedSink.forward(swap, sink)));
		}
	}
}
