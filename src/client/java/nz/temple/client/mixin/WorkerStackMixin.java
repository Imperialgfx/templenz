//? if >=26.3 {
/*package nz.temple.client.mixin;

import nz.temple.client.util.StackPrimer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.util.Util$2")
public abstract class WorkerStackMixin {
	// 26.3 worker threads blow their stack on startup with natives loaded, bump it
	@Inject(method = "onStart", at = @At("HEAD"))
	private void temple$primeStack(CallbackInfo ci) {
		StackPrimer.prime();
	}
}
*///?}
