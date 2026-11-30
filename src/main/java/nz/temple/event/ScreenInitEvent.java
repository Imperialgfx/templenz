package nz.temple.event;

public final class ScreenInitEvent<S> {
	private final S screen;
	private final int width;
	private final int height;

	public ScreenInitEvent(S screen, int width, int height) {
		this.screen = screen;
		this.width = width;
		this.height = height;
	}

	public S screen() {
		return screen;
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}
}
