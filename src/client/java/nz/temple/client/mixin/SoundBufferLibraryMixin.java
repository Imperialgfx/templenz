package nz.temple.client.mixin;

import com.mojang.blaze3d.audio.SoundBuffer;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import nz.temple.client.audio.CustomHitBuffer;

import java.util.concurrent.CompletableFuture;

@Mixin(SoundBufferLibrary.class)
public abstract class SoundBufferLibraryMixin {
	@Inject(method = "getCompleteBuffer", at = @At("HEAD"), cancellable = true)
	private void temple$customHit(Identifier path, CallbackInfoReturnable<CompletableFuture<SoundBuffer>> cir) {
		if (CustomHitBuffer.PATH.equals(path)) {
			CompletableFuture<SoundBuffer> custom = CustomHitBuffer.current();
			if (custom != null) {
				cir.setReturnValue(custom);
			}
		}
	}

	@Inject(method = "clear", at = @At("TAIL"))
	private void temple$clearCustomHit(CallbackInfo ci) {
		CustomHitBuffer.onLibraryClear();
	}
}
