package nz.temple.client.gui.widget;

import nz.temple.setting.BoolSetting;
import nz.temple.setting.EntitySelection;

public interface SettingHost {
	MenuCanvas canvas();

	void toggle(BoolSetting setting);

	void openPicker(EntitySelection selection);

	void hover(Object key, String title, String help);

	default void openFullMenu() {
	}
}
