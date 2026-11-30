package nz.temple.client.mixin;

import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import nz.temple.client.modules.client.StreamerMode;

@Mixin(Hud.class)
public abstract class StreamerModeHudMixin {
	//? if >=26 {
	private static final String SLOT = "extractSlot";
	private static final String SIDEBAR = "extractScoreboardSidebar";
	//?} else {
	/*private static final String SLOT = "renderSlot";
	private static final String SIDEBAR = "renderScoreboardSidebar";
	*///?}

	@Inject(method = SLOT, at = @At("HEAD"), cancellable = true)
	private void temple$hideHotbarSlot(CallbackInfo ci) {
		if (StreamerMode.hidesHotbar()) {
			ci.cancel();
		}
	}

	@Inject(method = SIDEBAR, at = @At("HEAD"), cancellable = true)
	private void temple$hideSidebar(CallbackInfo ci) {
		if (StreamerMode.hidesScoreboard()) {
			ci.cancel();
		}
	}
}
