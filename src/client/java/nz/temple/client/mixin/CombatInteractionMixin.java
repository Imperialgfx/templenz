package nz.temple.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import nz.temple.client.TempleNzClient;
import nz.temple.client.modules.combat.Criticals;
import nz.temple.client.modules.combat.Reach;
import nz.temple.client.modules.combat.ShieldBreaker;
import nz.temple.client.util.DetachedCamera;

@Mixin(MultiPlayerGameMode.class)
public class CombatInteractionMixin {
	@Unique private nz.temple.client.util.Hotbar.Swap temple$restore;
	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void temple$attack(Player player, Entity target, CallbackInfo ci) {
		temple$restore = null;
		if (DetachedCamera.freecam()) { ci.cancel(); return; }
		if (player != Minecraft.getInstance().player || !(player instanceof LocalPlayer local)) return;
		Criticals criticals = Criticals.instance();
		if (criticals != null && criticals.beforeAttack(local, target)) { ci.cancel(); return; }
		if (TempleNzClient.modules() != null) {
			ShieldBreaker breaker = TempleNzClient.modules().get(ShieldBreaker.class);
			temple$restore = breaker == null ? null : breaker.select(local, target, true);
		}
		nz.temple.client.modules.combat.AttributeSwap swap = nz.temple.client.modules.combat.AttributeSwap.instance();
		if (temple$restore == null && swap != null) temple$restore = swap.select(local, target);
		Reach reach = Reach.instance();
		if (reach != null) reach.beforeAttack(local, target);
	}
	@Inject(method = "attack", at = @At("TAIL"))
	private void temple$afterAttack(Player player, Entity target, CallbackInfo ci) {
		if (temple$restore != null) {
			temple$restore.close();
			temple$restore = null;
		}
		if (player == Minecraft.getInstance().player && player instanceof LocalPlayer local) {
			nz.temple.client.util.CombatAttacks.executed(local, target);
			Reach reach = Reach.instance();
			if (reach != null) reach.afterAttack(local);
			nz.temple.client.util.CombatTracker.attacked(target);
			Criticals criticals = Criticals.instance();
			if (criticals != null) criticals.afterAttack(local, target);
		}
		if (player == Minecraft.getInstance().player) {
			nz.temple.client.util.VanillaFx.attacked(target);
		}
	}
}
