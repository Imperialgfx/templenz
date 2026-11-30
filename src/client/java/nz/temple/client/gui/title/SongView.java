package nz.temple.client.gui.title;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.client.render.Ui;

public interface SongView {
	SongView NONE = new SongView() {
		@Override
		public float shown() {
			return 0;
		}

		@Override
		public float advance() {
			return 0;
		}

		@Override
		public void draw(Ui ui, GuiGraphicsExtractor g, float dw, float dh, float open, float show, TitlePanel panel) {
		}
	};

	float shown();

	float advance();

	void draw(Ui ui, GuiGraphicsExtractor g, float dw, float dh, float open, float show, TitlePanel panel);
}
