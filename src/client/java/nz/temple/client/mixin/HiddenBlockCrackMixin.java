package nz.temple.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import nz.temple.client.modules.render.PlaceAnimation;
import nz.temple.client.util.BlockHider;

@Mixin(LevelExtractor.class)
public abstract class HiddenBlockCrackMixin {
	@Inject(method = "extractBlockDestroyAnimation", at = @At("TAIL"))
	private void temple$noCrackOnHidden(Camera camera, LevelRenderState state, CallbackInfo ci) {
		if (!state.blockBreakingRenderStates.isEmpty()) {
			if (nz.temple.client.util.VanillaFx.hidesVanillaCracks()) {
				state.blockBreakingRenderStates.clear();
				return;
			}
			//? if >=26 {
			state.blockBreakingRenderStates.removeIf(s -> BlockHider.hidden(s.blockPos()) || PlaceAnimation.hidden(s.blockPos()));
			//?} else {
			/*state.blockBreakingRenderStates.removeIf(s -> BlockHider.hidden(s.blockPos) || PlaceAnimation.hidden(s.blockPos));
			*///?}
		}
	}
}
