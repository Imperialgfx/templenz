package nz.temple.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import nz.temple.client.render.WorldEffects;

//? if >=26.3 {
/*@Mixin(targets = "net.minecraft.client.ClientClockManager$ClientClockInstance")
public abstract class WorldEffectClockMixin {
	@Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true)
	private void temple$effectTime(CallbackInfoReturnable<Long> cir) {
*///?} else if >=26 {
@Mixin(net.minecraft.client.ClientClockManager.class)
public abstract class WorldEffectClockMixin {
	@Inject(method = "getTotalTicks", at = @At("RETURN"), cancellable = true)
	private void temple$effectTime(CallbackInfoReturnable<Long> cir) {
//?} else {
/*
@Mixin(net.minecraft.client.multiplayer.ClientLevel.ClientLevelData.class)
public abstract class WorldEffectClockMixin {
	@Inject(method = "getDayTime", at = @At("RETURN"), cancellable = true)
	private void temple$effectTime(CallbackInfoReturnable<Long> cir) {
*///?}
		long real = cir.getReturnValueJ();
		long shown = WorldEffects.clock(real);
		if (shown != real) {
			cir.setReturnValue(shown);
		}
	}
}
