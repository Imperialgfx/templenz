package nz.temple.client.util;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import nz.temple.client.TempleNzClient;
import nz.temple.event.EventBus;
import nz.temple.event.PacketSendEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class CombatPacketTrace {
	private CombatPacketTrace() { }

	@SuppressWarnings("rawtypes")
	public static AutoCloseable observe(Consumer<String> listener) {
		if (!FabricLoader.getInstance().isDevelopmentEnvironment()) {
			throw new IllegalStateException("Combat packet observation is development-only");
		}
		EventBus bus = TempleNzClient.modules().bus();
		EventBus.Subscription<PacketSendEvent> subscription = new EventBus.Subscription<>(listener, PacketSendEvent.class, event -> {
			String kind = kind(event.packet());
			if (kind != null) listener.accept(kind);
		});
		bus.subscribe(subscription);
		return () -> bus.unsubscribe(subscription);
	}

	public static void startLogging() {
		if (!FabricLoader.getInstance().isDevelopmentEnvironment() || !Boolean.getBoolean("temple.combatTrace")) return;
		System.out.println("TEMPLE_COMBAT_REVISION fence-visibility-v4 strict-hits-default");
		List<String> frame = new ArrayList<>();
		observe(kind -> {
			synchronized (frame) {
				if (frame.size() < 128) frame.add(kind);
				if (kind.equals("END")) {
					if (frame.contains("ATTACK")) System.out.println("TEMPLE_COMBAT_WIRE " + String.join(" ", frame));
					frame.clear();
				}
			}
		});
	}

	private static String kind(Object packet) {
		if (packet instanceof ServerboundMovePlayerPacket) return "MOVE";
		if (packet instanceof ServerboundClientTickEndPacket) return "END";
		if (packet instanceof ServerboundPlayerInputPacket) return Rotations.movementFixed() ? "INPUT_FIXED" : "INPUT";
		if (packet instanceof ServerboundSetCarriedItemPacket) return "SLOT";
		//? if >=26 {
		if (packet instanceof net.minecraft.network.protocol.game.ServerboundAttackPacket) return "ATTACK";
		if (packet instanceof ServerboundInteractPacket) return "INTERACT";
		//?} else {
		/*if (packet instanceof ServerboundInteractPacket interact) {
			boolean[] attack = {false};
			interact.dispatch(new ServerboundInteractPacket.Handler() {
				public void onInteraction(net.minecraft.world.InteractionHand hand) { }
				public void onInteraction(net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.Vec3 at) { }
				public void onAttack() { attack[0] = true; }
			});
			return attack[0] ? "ATTACK" : "INTERACT";
		}
		*///?}
		//? if >=26.3 {
		/*if (packet instanceof net.minecraft.network.protocol.game.ServerboundPunchPacket) return "SWING";
		*///?} else {
		if (packet instanceof net.minecraft.network.protocol.game.ServerboundSwingPacket) return "SWING";
		//?}
		return null;
	}
}
