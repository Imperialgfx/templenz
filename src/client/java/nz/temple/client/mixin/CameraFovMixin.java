package nz.temple.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import nz.temple.client.modules.render.Zoom;

//? if >=26 {
@Mixin(net.minecraft.client.Camera.class)
public abstract class CameraFovMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void temple$zoom(float partial, CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(Zoom.fov(cir.getReturnValue()));
	}
}
//?} else {
/*
@Mixin(net.minecraft.client.renderer.GameRenderer.class)
public abstract class CameraFovMixin {
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void temple$zoom(net.minecraft.client.Camera camera, float partial, boolean useOption, CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(Zoom.fov(cir.getReturnValue()));
	}
}
*///?}
