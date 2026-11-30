package nz.temple.client.gui.title;

import net.minecraft.client.Minecraft;
import nz.temple.client.audio.UiSounds;
import nz.temple.client.render.Icons;

import java.util.ArrayList;
import java.util.List;

public final class TitleMenu {
	public record Item(String label, Icons.Icon icon, Runnable action, TitlePanel panel) {
	}

	private final TitleCanvas c;
	private final List<Item> items = new ArrayList<>();
	private int hovered = -1;
	private int pressed = -1;
	private double pressedAt;

	public TitleMenu(TitleCanvas c) {
		this.c = c;
	}

	public List<Item> items() {
		return items;
	}

	public int size() {
		return items.size();
	}

	public Item get(int index) {
		return items.get(index);
	}

	public int hovered() {
		return hovered;
	}

	public void hover(int index) {
		if (index != hovered && index >= 0) {
			UiSounds.hover();
		}
		hovered = index;
	}

	public int active(TitlePanel panel) {
		int active = -1;
		for (int i = 0; i < items.size(); i++) {
			if (items.get(i).panel() != TitlePanel.NONE && items.get(i).panel() == panel) {
				active = i;
			}
		}
		return active;
	}

	public boolean disabled(Item item) {
		return item.panel() == TitlePanel.SERVERS && !Minecraft.getInstance().allowsMultiplayer();
	}

	public float press(int index) {
		return pressed == index ? (float) Math.max(0, 1 - (c.time() - pressedAt) / 0.22) : 0;
	}

	public void hit(int index, float x0, float y0, float x1, float y1) {
		Item item = items.get(index);
		c.hit(x0, y0, x1, y1, () -> {
			pressed = index;
			pressedAt = c.time();
			item.action().run();
		}, item.panel() == TitlePanel.NONE);
	}
}
