package nz.temple.module;

public enum Category {
	COMBAT("Combat"),
	HVH("HVH"),
	MOVEMENT("Movement"),
	RENDER("Render"),
	COSMETICS("Cosmetics"),
	WORLD("World"),
	PLAYER("Player"),
	CLIENT("Client");

	private final String displayName;

	Category(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}
}
