package nz.temple.client.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class VanillaBreakParticlesMixin {
	@Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
	private void temple$noBreakParticles(BlockPos pos, BlockState state, CallbackInfo ci) {
		if (nz.temple.client.util.VanillaFx.replacesBreakParticles(pos)) {
			ci.cancel();
		}
	}

	//? if >=26.3 {
	/*@Inject(method = "addBreakingParticles", at = @At("HEAD"), cancellable = true)
	*///?} else {
	@Inject(method = "addBreakingBlockEffect", at = @At("HEAD"), cancellable = true)
	//?}
	private void temple$noMiningParticles(CallbackInfo ci) {
		if (nz.temple.client.util.VanillaFx.hidesVanillaCracks()) {
			ci.cancel();
		}
	}
}
