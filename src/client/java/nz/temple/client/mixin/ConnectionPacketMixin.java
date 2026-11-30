package nz.temple.client.mixin;

import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import nz.temple.client.TempleNzClient;
import nz.temple.client.modules.movement.Blink;
import nz.temple.client.modules.movement.NoFall;
import nz.temple.event.PacketReceiveEvent;
import nz.temple.event.PacketSendEvent;

@Mixin(Connection.class)
public class ConnectionPacketMixin {
	@Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V", at = @At("HEAD"), cancellable = true)
	private void temple$send(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo ci) {
		if (TempleNzClient.listening(PacketSendEvent.class) && TempleNzClient.post(new PacketSendEvent<>(packet)).isCancelled()) {
			ci.cancel();
			return;
		}
		NoFall.outgoing(packet);
		if (Blink.intercept(packet) || nz.temple.client.modules.combat.FakeLag.intercept((Connection) (Object) this, packet)) {
			ci.cancel();
		}
	}

	@Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
	private void temple$receive(ChannelHandlerContext context, Packet<?> packet, CallbackInfo ci) {
		if (TempleNzClient.listening(PacketReceiveEvent.class) && TempleNzClient.post(new PacketReceiveEvent<>(packet)).isCancelled()) {
			ci.cancel();
		}
	}
}
