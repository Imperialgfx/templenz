package nz.temple.client.render;

import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSink;
import nz.temple.client.modules.render.Spoof;
import nz.temple.ui.TextSwap;

public final class SwappedSink implements FormattedCharSink {
	private final FormattedCharSink reader;
	private final TextSwap swap;
	private final TextSwap.Forward forward;

	private SwappedSink(TextSwap swap, FormattedCharSink reader, boolean leftToRight) {
		this.reader = reader;
		this.swap = swap;
		this.forward = leftToRight ? swap.forward() : null;
	}

	public static SwappedSink forward(TextSwap swap, FormattedCharSink reader) {
		return new SwappedSink(swap, reader, true);
	}

	public static SwappedSink backward(TextSwap swap, FormattedCharSink reader) {
		return new SwappedSink(swap, reader, false);
	}

	public static TextSwap wanted(String text, FormattedCharSink reader) {
		if (reader instanceof SwappedSink) {
			return null;
		}
		return Spoof.swap(text);
	}

	@Override
	public boolean accept(int position, Style style, int codepoint) {
		int chars = Character.charCount(codepoint);
		int original = forward != null ? forward.position(position, chars) : swap.backward(position, chars);
		return reader.accept(original, style, codepoint);
	}
}
