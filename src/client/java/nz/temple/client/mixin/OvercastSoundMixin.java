package nz.temple.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import nz.temple.client.render.snow.Overcast;

//? if >=26 {
@Mixin(net.minecraft.client.multiplayer.ClientLevel.class)
public abstract class OvercastSoundMixin {
	@Inject(method = "tickWeatherEffects", at = @At("HEAD"), cancellable = true)
	private void temple$quiet(CallbackInfo ci) {
		if (Overcast.active()) {
			ci.cancel();
		}
	}
}
//?} else {
/*
@Mixin(net.minecraft.client.renderer.WeatherEffectRenderer.class)
public abstract class OvercastSoundMixin {
	@Inject(method = "tickRainParticles", at = @At("HEAD"), cancellable = true)
	private void temple$quiet(CallbackInfo ci) {
		if (Overcast.active()) {
			ci.cancel();
		}
	}
}
*///?}
