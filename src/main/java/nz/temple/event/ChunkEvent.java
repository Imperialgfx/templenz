package nz.temple.event;

public final class ChunkEvent<C> {
	private final C chunk;
	private final boolean loaded;

	private ChunkEvent(C chunk, boolean loaded) {
		this.chunk = chunk;
		this.loaded = loaded;
	}

	public static <C> ChunkEvent<C> loaded(C chunk) {
		return new ChunkEvent<>(chunk, true);
	}

	public static <C> ChunkEvent<C> unloaded(C chunk) {
		return new ChunkEvent<>(chunk, false);
	}

	public C chunk() {
		return chunk;
	}

	public boolean isLoaded() {
		return loaded;
	}
}
