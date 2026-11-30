package nz.temple.client.gui.widget;

import nz.temple.setting.Setting;

public interface SettingWidget<S extends Setting<?>> {
	void draw(SettingRow row, S setting);
}
