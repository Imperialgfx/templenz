package nz.temple.event;

import java.util.List;

public final class TooltipEvent<S, L> {
	private final S stack;
	private final List<L> lines;

	public TooltipEvent(S stack, List<L> lines) {
		this.stack = stack;
		this.lines = lines;
	}

	public S stack() {
		return stack;
	}

	public List<L> lines() {
		return lines;
	}
}
