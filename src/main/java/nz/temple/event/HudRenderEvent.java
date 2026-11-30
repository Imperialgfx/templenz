package nz.temple.event;

public final class HudRenderEvent<C> {
	private final C context;
	private final float partialTick;

	public HudRenderEvent(C context, float partialTick) {
		this.context = context;
		this.partialTick = partialTick;
	}

	public C context() {
		return context;
	}

	public float partialTick() {
		return partialTick;
	}
}
