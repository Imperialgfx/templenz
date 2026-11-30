package nz.temple.util;

public final class HotbarSlots {
	public static final int SIZE = 9;
	public static final int FIRST_MENU_SLOT = 36;

	private HotbarSlots() {
	}

	public static boolean isSlot(int slot) {
		return slot >= 0 && slot < SIZE;
	}

	public static int menuSlot(int slot) {
		if (!isSlot(slot)) {
			throw new IllegalArgumentException("not a hotbar slot: " + slot);
		}
		return FIRST_MENU_SLOT + slot;
	}

	public static int fromMenuSlot(int menuSlot) {
		int slot = menuSlot - FIRST_MENU_SLOT;
		return isSlot(slot) ? slot : -1;
	}
}
