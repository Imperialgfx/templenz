package nz.temple.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import nz.temple.client.modules.client.StreamerMode;

@Mixin(AbstractContainerScreen.class)
public abstract class StreamerModeContainerMixin {
	//? if >=26 {
	private static final String SLOT = "extractSlot";
	private static final String TOOLTIP = "extractTooltip";
	private static final String CARRIED = "extractCarriedItem";
	//?} else {
	/*private static final String SLOT = "renderSlot";
	private static final String TOOLTIP = "renderTooltip";
	private static final String CARRIED = "renderCarriedItem";
	*///?}

	@Shadow
	protected Slot hoveredSlot;

	@Inject(method = SLOT, at = @At("HEAD"), cancellable = true)
	private void temple$hideSlot(net.minecraft.client.gui.GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		if (StreamerMode.hidesSlot(slot)) {
			ci.cancel();
		}
	}

	@Inject(method = TOOLTIP, at = @At("HEAD"), cancellable = true)
	private void temple$hideTooltip(CallbackInfo ci) {
		if (StreamerMode.hidesSlot(hoveredSlot)) {
			ci.cancel();
		}
	}

	@Inject(method = CARRIED, at = @At("HEAD"), cancellable = true)
	private void temple$hideCarried(CallbackInfo ci) {
		if (StreamerMode.hidesCarried()) {
			ci.cancel();
		}
	}
}
