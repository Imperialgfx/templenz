package nz.temple.util;

public enum RotationPriority {
	COSMETIC(10),
	COMBAT(100),
	TOWER(140),
	SCAFFOLD(150);

	private final int value;

	RotationPriority(int value) {
		this.value = value;
	}

	public int value() {
		return value;
	}

	public boolean outranks(RotationPriority other) {
		return value >= other.value;
	}
}
