package nz.temple.event;

public final class WorldRenderEvent<C> {
	public enum Stage {
		SUBMITS,
		AFTER_OPAQUE_TERRAIN
	}

	private final Stage stage;
	private final C context;

	public WorldRenderEvent(Stage stage, C context) {
		this.stage = stage;
		this.context = context;
	}

	public Stage stage() {
		return stage;
	}

	public C context() {
		return context;
	}
}
