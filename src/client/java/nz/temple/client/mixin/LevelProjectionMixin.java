package nz.temple.client.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import nz.temple.client.render.LevelProjection;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(GameRenderer.class)
public abstract class LevelProjectionMixin {
	@ModifyArg(method = "renderLevel", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"))
	private Matrix4f temple$levelProjection(Matrix4f projection) {
		nz.temple.client.compat.Gpu.reserveSequentialIndices();
		//? if >=26 {
		CameraRenderState camera = ((GameRenderer) (Object) this).gameRenderState().levelRenderState.cameraRenderState;
		//?} else {
		/*CameraRenderState camera = null;
		if (camera == null) return projection;
		*///?}
		if (camera.viewRotationMatrix != null && camera.projectionMatrix != null) {
			LevelProjection.capture(projection, camera.projectionMatrix, camera.viewRotationMatrix);
		}
		return projection;
	}
}
