package nz.temple.client.mixin;

import net.minecraft.client.Minecraft;
import nz.temple.client.TempleNzClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class CombatInputPhaseMixin {
	@Inject(method = "handleKeybinds", at = @At("HEAD"))
	private void temple$combatInput(CallbackInfo ci) {
		TempleNzClient.preMovementTick();
	}
}
