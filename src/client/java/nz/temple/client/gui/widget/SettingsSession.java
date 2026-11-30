package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.setting.ColorSetting;
import nz.temple.setting.KeybindSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.TextSetting;

import java.util.function.Supplier;

public final class SettingsSession {
	private KeybindSetting listening;
	private boolean listeningModule;
	private TextSetting editing;
	private TextInput editInput;
	private ModeSetting dropdown;
	private float[] dropdownAnchor;
	private ColorSetting colorOpen;
	private final ColorPicker colors = new ColorPicker();

	public KeybindSetting listening() {
		return listening;
	}

	public boolean listeningModule() {
		return listeningModule;
	}

	public void listen(KeybindSetting key, boolean moduleKey) {
		listening = key;
		listeningModule = moduleKey;
	}

	public void stopListening() {
		listening = null;
	}

	public TextSetting editing() {
		return editing;
	}

	public void edit(TextSetting text) {
		if (text != editing) {
			editInput = text == null ? null : new TextInput(text.maxLength(), false);
			if (editInput != null) {
				editInput.set(text.get());
			}
		}
		editing = text;
	}

	public TextInput editInput() {
		if (editing != null && !editing.get().equals(editInput.text())) {
			editInput.set(editing.get());
		}
		return editInput;
	}

	public boolean editKey(int key, boolean ctrl, Supplier<String> clipboard) {
		if (editing == null) {
			return false;
		}
		TextInput input = editInput();
		if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
			edit(null);
		} else if (ctrl && key == InputConstants.KEY_V) {
			String clip = clipboard.get();
			if (clip != null && input.type(clip.trim().replace("\n", "").replace("\r", ""))) {
				editing.set(input.text());
			}
		} else if (input.key(key, ctrl) == TextInput.Result.CHANGED) {
			editing.set(input.text());
		}
		return true;
	}

	public boolean editType(String typed) {
		if (editing == null) {
			return false;
		}
		if (editInput().type(typed)) {
			editing.set(editInput.text());
		}
		return true;
	}

	public ModeSetting dropdown() {
		return dropdown;
	}

	public void dropdown(ModeSetting mode) {
		dropdown = mode;
	}

	public float[] dropdownAnchor() {
		return dropdownAnchor;
	}

	public void dropdownAnchor(float[] anchor) {
		dropdownAnchor = anchor;
	}

	public ColorSetting colorOpen() {
		return colorOpen;
	}

	public void colorOpen(ColorSetting color) {
		colorOpen = color;
	}

	public ColorPicker colors() {
		return colors;
	}

	public void clear() {
		listening = null;
		editing = null;
		editInput = null;
		dropdown = null;
		dropdownAnchor = null;
		colorOpen = null;
	}
}
