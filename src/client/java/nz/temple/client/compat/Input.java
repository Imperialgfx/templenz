package nz.temple.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

public final class Input {
	//? if >=26.3 {
	/*public static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYBOARD;
	*///?} else {
	public static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYSYM;
	//?}

	//? if >=26.3 {
	/*public static final int KEY_NUMPAD_SUBTRACT = org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_KP_MINUS;
	*///?} else {
	public static final int KEY_NUMPAD_SUBTRACT = org.lwjgl.glfw.GLFW.GLFW_KEY_KP_SUBTRACT;
	//?}

	//? if >=26.3 {
	/*public static final int LAST_MOUSE_BUTTON = InputConstants.MOUSE_BUTTON_8;
	*///?} else {
	public static final int LAST_MOUSE_BUTTON = org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LAST;
	//?}

	private Input() {
	}

	public static boolean isKeyDown(Window window, int key) {
		//? if >=26.3 {
		/*return InputConstants.isKeyDown(key);
		*///?} else {
		return InputConstants.isKeyDown(window, key);
		//?}
	}

	public static void startTyping(Object owner) {
		//? if >=26.3 {
		/*net.minecraft.client.Minecraft.getInstance().textInputManager().startTextInput(owner);
		*///?}
	}

	public static boolean isMouseDown(Window window, int button) {
		if (button < 0 || button > LAST_MOUSE_BUTTON) {
			return false;
		}
		//? if >=26.3 {
		/*
		return button > 0 && (org.lwjgl.sdl.SDLMouse.SDL_GetMouseState((java.nio.FloatBuffer) null, null) & (1 << (button - 1))) != 0;
		*///?} else {
		return org.lwjgl.glfw.GLFW.glfwGetMouseButton(window.handle(), button) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
		//?}
	}
}
