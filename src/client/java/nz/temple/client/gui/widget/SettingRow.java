package nz.temple.client.gui.widget;

public final class SettingRow {
	public Look look = Look.GLASS;
	public SettingHost host;
	public SettingsSession session;
	public String label = "";
	public boolean moduleKey;
	public boolean hovered;

	public float windowX;
	public float windowW;
	public float left;
	public float right;
	public float hitLeft;
	public float hitRight;
	public float y;
	public float h;
	public float controlX;
	public float top = Float.NEGATIVE_INFINITY;
	public float bottom = Float.POSITIVE_INFINITY;

	public MenuCanvas canvas() {
		return host.canvas();
	}

	public float cy() {
		return y + h / 2;
	}

	public MenuCanvas.Handler primary;

	public void hit(float x0, float x1, MenuCanvas.Handler handler) {
		float a = Math.max(y, top);
		float b = Math.min(y + h, bottom);
		if (primary == null) {
			primary = handler;
		}
		if (b > a) {
			canvas().hit(x0, a, x1 - x0, b - a, handler);
		}
	}

	public boolean over(float x0, float x1) {
		float a = Math.max(y, top);
		float b = Math.min(y + h, bottom);
		MenuCanvas c = canvas();
		return b > a && c.mouseX() >= x0 && c.mouseX() < x1 && c.mouseY() >= a && c.mouseY() < b;
	}
}
