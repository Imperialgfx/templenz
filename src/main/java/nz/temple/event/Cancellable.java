package nz.temple.event;

public abstract class Cancellable {
	private boolean cancelled;

	public final void cancel() {
		cancelled = true;
	}

	public final boolean isCancelled() {
		return cancelled;
	}
}
