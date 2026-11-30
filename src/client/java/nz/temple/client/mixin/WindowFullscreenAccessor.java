package nz.temple.client.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Window.class)
public interface WindowFullscreenAccessor {
	//? if >=26 {
	@Accessor("exclusiveFullscreen")
	//?} else {
	/*@Accessor("fullscreen")
	*///?}
	boolean templenz$exclusiveFullscreen();

	@Mutable
	//? if >=26 {
	@Accessor("exclusiveFullscreen")
	//?} else {
	/*@Accessor("fullscreen")
	*///?}
	void templenz$setExclusiveFullscreen(boolean exclusive);
}
