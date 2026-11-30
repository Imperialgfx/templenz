package nz.temple.client.gui.title;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Ui;

import java.util.List;

public interface PanelContent {
	record HeaderAction(String label, Icons.Icon icon, Runnable action, boolean accent) {
	}

	String title();

	String subtitle();

	int rows();

	String emptyText();

	String rowKey(int index);

	String primaryLabel();

	String hint();

	List<HeaderAction> headerActions();

	void drawRow(Ui ui, GuiGraphicsExtractor g, int index, float x, float y, float w, float h, float alpha);

	void activate(int index);

	void edit(int index);

	void delete(int index, Runnable deleted);

	void load();

	void close();

	default boolean refreshable() {
		return false;
	}
}
