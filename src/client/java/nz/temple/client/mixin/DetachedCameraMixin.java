package nz.temple.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import nz.temple.client.util.DetachedCamera;

@Mixin(Camera.class)
public abstract class DetachedCameraMixin {
	@Shadow private boolean detached;
	@Shadow protected abstract void setPosition(Vec3 pos);
	@Shadow protected abstract void setRotation(float yaw, float pitch);
	@Shadow protected abstract void move(float forward, float up, float left);
	@Shadow private float getMaxZoom(float distance) { throw new AssertionError(); }

	//? if >=26 {
	@Inject(method = "alignWithEntity", at = @At("HEAD"), cancellable = true)
	private void temple$camera(float delta, CallbackInfo ci) {
		if (temple$place(delta)) {
			ci.cancel();
		}
	}
	//?} else {
	/*
	@Inject(method = "setup", at = @At("TAIL"))
	private void temple$camera(net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity entity, boolean thirdPerson,
			boolean mirror, float delta, CallbackInfo ci) {
		temple$place(delta);
	}
	*///?}

	private boolean temple$place(float delta) {
		if (!DetachedCamera.active()) return false;
		detached = true;
		setRotation(DetachedCamera.yaw(), DetachedCamera.pitch());
		if (DetachedCamera.freecam()) {
			setPosition(DetachedCamera.position(delta));
		} else {
			setPosition(Minecraft.getInstance().player.getEyePosition(delta));
			float distance = DetachedCamera.distance();
			move(-(DetachedCamera.cameraNoclip() ? distance : getMaxZoom(distance)), 0, 0);
		}
		return true;
	}

	@Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
	private void temple$noclipZoom(float distance, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Float> cir) {
		if (!DetachedCamera.active() && nz.temple.client.modules.render.CleanView.cameraNoclip()) {
			cir.setReturnValue(distance);
		}
	}

	//? if >=26 {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	//? if >=26.3 {
	/*private void temple$disableSmartCull(CameraRenderState state, net.minecraft.client.DeltaTracker delta, CallbackInfo ci) {
	*///?} else {
	private void temple$disableSmartCull(CameraRenderState state, float delta, CallbackInfo ci) {
	//?}
		if (DetachedCamera.throughWalls()) {
			state.smartCull = false;
		}
	}
	//?}
}
