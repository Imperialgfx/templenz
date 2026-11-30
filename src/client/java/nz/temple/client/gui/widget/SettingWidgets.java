package nz.temple.client.gui.widget;

import nz.temple.setting.ActionSetting;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ColorSetting;
import nz.temple.setting.EntitySelection;
import nz.temple.setting.FileSetting;
import nz.temple.setting.KeybindSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NamespaceListSetting;
import nz.temple.setting.NumberSetting;
import nz.temple.setting.Setting;
import nz.temple.setting.TextSetting;

import java.util.HashMap;
import java.util.Map;

public final class SettingWidgets {
	private static final Map<Class<?>, SettingWidget<?>> BY_CLASS = new HashMap<>();

	static {
		register(BoolSetting.class, new BoolWidget());
		register(NumberSetting.class, new NumberWidget());
		register(ModeSetting.class, new ModeWidget());
		register(ColorSetting.class, new ColorWidget());
		register(KeybindSetting.class, new KeybindWidget());
		register(TextSetting.class, new TextWidget());
		register(FileSetting.class, new FileWidget());
		register(EntitySelection.class, new EntitySelectionWidget());
		register(ActionSetting.class, new ActionWidget());
		register(NamespaceListSetting.class, new NamespaceListWidget());
	}

	private SettingWidgets() {
	}

	private static <S extends Setting<?>> void register(Class<S> type, SettingWidget<S> widget) {
		BY_CLASS.put(type, widget);
	}

	@SuppressWarnings("unchecked")
	public static <S extends Setting<?>> SettingWidget<S> of(S setting) {
		for (Class<?> type = setting.getClass(); type != null; type = type.getSuperclass()) {
			SettingWidget<?> widget = BY_CLASS.get(type);
			if (widget != null) {
				return (SettingWidget<S>) widget;
			}
		}
		return null;
	}

	public static boolean adjust(Object setting, int direction, boolean big) {
		if (setting instanceof NumberSetting n) {
			NumberWidget.nudge(n, direction, big);
			return true;
		}
		if (setting instanceof ModeSetting mode) {
			ModeWidget.cycle(mode, direction);
			return true;
		}
		return false;
	}

	public static <S extends Setting<?>> void draw(SettingRow row, S setting) {
		SettingWidget<S> widget = of(setting);
		if (widget != null) {
			widget.draw(row, setting);
		} else if (row.look == Look.SIMPLE) {
			SimpleLook.openInGlassMenu(row, setting);
		}
	}
}
