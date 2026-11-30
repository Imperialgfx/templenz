package nz.temple.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacketData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import nz.temple.client.util.ServerLight;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketLightMixin {
	@Inject(method = "applyLightData", at = @At("HEAD"))
	private void temple$serverLight(int x, int z, ClientboundLightUpdatePacketData data, boolean update, CallbackInfo ci) {
		var level = Minecraft.getInstance().level;
		if (data == null || level == null) {
			return;
		}
		nz.temple.client.modules.render.LightChanges changes = nz.temple.client.TempleNzClient.module(nz.temple.client.modules.render.LightChanges.class);
		if (changes != null && changes.isEnabled()) {
			//? if >=26.3 {
			/*changes.ingest(x, z, data.blockYMask(), data.emptyBlockYMask(), data.blockUpdates(), level.getMinSectionY() - 1,
					level.getSectionsCount() + 2, update);
			*///?} else {
			changes.ingest(x, z, data.getBlockYMask(), data.getEmptyBlockYMask(), data.getBlockUpdates(), level.getMinSectionY() - 1,
					level.getSectionsCount() + 2, update);
			//?}
		}
		if (!ServerLight.enabled()) {
			return;
		}
		//? if >=26.3 {
		/*ServerLight.ingest(x, z, data.blockYMask(), data.emptyBlockYMask(), data.blockUpdates(), level.getMinSectionY() - 1);
		*///?} else {
		ServerLight.ingest(x, z, data.getBlockYMask(), data.getEmptyBlockYMask(), data.getBlockUpdates(), level.getMinSectionY() - 1);
		//?}
	}
}
