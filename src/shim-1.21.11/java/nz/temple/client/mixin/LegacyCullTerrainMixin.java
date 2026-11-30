package nz.temple.client.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LevelRenderer.class, priority = 1100)
public abstract class LegacyCullTerrainMixin {
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "cullTerrain", require = 0, at = @At(value = "FIELD",
			target = "Lnet/minecraft/client/Minecraft;smartCull:Z"))
	private boolean temple$smartCull(boolean smartCull) {
		return smartCull && !nz.temple.client.util.DetachedCamera.throughWalls();
	}
}
