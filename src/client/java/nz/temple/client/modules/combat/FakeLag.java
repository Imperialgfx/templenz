package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.render.WorldEsp;
import nz.temple.client.util.Friends;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ColorSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class FakeLag extends Module {
	private static volatile FakeLag instance;

	private final ModeSetting mode;
	private final NumberSetting lag;
	private final NumberSetting jitter;
	private final ModeSetting hold;
	private final BoolSetting nearPlayers;
	private final NumberSetting range;
	private final BoolSetting flushOnAttack;
	private final BoolSetting flushWhenHurt;
	private final NumberSetting maxPackets;
	private final BoolSetting render;
	private final ColorSetting color;

	private record Held(Packet<?> packet, long releaseAt) {
	}

	private final ArrayDeque<Held> held = new ArrayDeque<>();
	private boolean flushing;
	private long pulseEnds;
	private volatile Vec3 serverPos;
	private int lastHurt;
	private volatile boolean passThisTick;

	public FakeLag() {
		super("Fake Lag", Category.COMBAT, "Makes you appear laggy to other players while your hits still register at your real position.");
		instance = this;
		mode = add(new ModeSetting("Mode", List.of("Pulse", "Constant"), "Pulse")
				.describe("Pulse holds packets and releases them together, repeatedly, so you appear to freeze and teleport. Constant "
						+ "delays everything by the same amount, so you move smoothly but behind your real position."));
		lag = add(new NumberSetting("Lag", 400, 50, 2000, 25, " ms")
				.describe("How long each hold lasts (Pulse), or the delay applied (Constant)."));
		jitter = add(new NumberSetting("Jitter", 30, 0, 100, 5, "%")
				.describe("Randomly varies each hold so the lag looks less regular.")
				.visibleWhen(() -> mode.is("Pulse")));
		hold = add(new ModeSetting("Hold", List.of("Everything", "Movement"), "Everything")
				.describe("Everything holds all packets in order, which looks the same as a poor connection. Movement only holds position, "
						+ "rotation and input packets, so chat and keep-alives are sent immediately."));
		group();
		nearPlayers = add(new BoolSetting("Only near players", true)
				.describe("Only lags while another player is nearby."));
		range = add(new NumberSetting("Range", 10, 3, 32, 1, " b").describe("How close a player needs to be.")
				.visibleWhen(nearPlayers::get));
		flushOnAttack = add(new BoolSetting("Send before hits", true)
				.describe("Sends all held packets when you attack, so the hit registers from your real position."));
		flushWhenHurt = add(new BoolSetting("Send when hit", true)
				.describe("Sends all held packets when you take damage, so knockback is applied at your real position instead of pulling "
						+ "you back."));
		maxPackets = add(new NumberSetting("Max held", 300, 20, 1000, 10, "")
				.describe("Sends everything once this many packets are queued."));
		group();
		render = add(new BoolSetting("Show server position", true).describe("Shows where the server and other players currently see you."));
		color = add(new ColorSetting("Color", 0xFFE8C872).themed().describe("Marker colour.").visibleWhen(render::get));
		on(TickEvent.class, e -> tick());
	}

	public static boolean intercept(net.minecraft.network.Connection connection, Packet<?> packet) {
		FakeLag f = instance;
		if (f == null || !f.isEnabled() || f.flushing) {
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || player.connection == null || connection != player.connection.getConnection()) {
			return false;
		}
		//? if >=26 {
		boolean attack = packet instanceof net.minecraft.network.protocol.game.ServerboundAttackPacket || packet instanceof ServerboundInteractPacket;
		//?} else {
		/*boolean attack = packet instanceof ServerboundInteractPacket;
		*///?}
		if (attack && f.flushOnAttack.get()) {
			f.flush();
			f.pulseEnds = System.currentTimeMillis() + f.holdLength();
			f.passThisTick = true;
			return false;
		}
		if (f.passThisTick) {
			if (packet instanceof net.minecraft.network.protocol.game.ServerboundClientTickEndPacket) {
				f.passThisTick = false;
			}
			return false;
		}
		if (!f.lagging(mc)) {
			return false;
		}
		boolean movement = packet instanceof ServerboundMovePlayerPacket || packet instanceof ServerboundMoveVehiclePacket
				|| packet instanceof ServerboundPlayerInputPacket || packet instanceof ServerboundPlayerCommandPacket;
		if (!movement && f.hold.is("Movement")) {
			return false;
		}
		long now = System.currentTimeMillis();
		synchronized (f.held) {
			f.held.add(new Held(packet, f.mode.is("Constant") ? now + Math.round(f.lag.get()) : 0));
		}
		return true;
	}

	private boolean lagging(Minecraft mc) {
		if (!nearPlayers.get()) {
			return true;
		}
		LocalPlayer self = mc.player;
		if (self == null || mc.level == null) {
			return false;
		}
		double r = range.get();
		for (Player p : mc.level.players()) {
			if (p != self && p.isAlive() && !Friends.isFriend(p) && p.distanceToSqr(self) <= r * r) {
				return true;
			}
		}
		return false;
	}

	private long holdLength() {
		double spread = jitter.get() / 100.0;
		double k = 1 + (ThreadLocalRandom.current().nextDouble() * 2 - 1) * spread;
		return Math.max(50, Math.round(lag.get() * k));
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null) {
			synchronized (held) {
				held.clear();
			}
			serverPos = null;
			return;
		}
		if (serverPos == null) {
			serverPos = player.position();
		}
		boolean hurt = player.hurtTime > lastHurt;
		lastHurt = player.hurtTime;
		int size;
		synchronized (held) {
			size = held.size();
		}
		long now = System.currentTimeMillis();
		if (size >= maxPackets.get() || hurt && flushWhenHurt.get() || !lagging(mc)) {
			flush();
			pulseEnds = now + holdLength();
			return;
		}
		if (mode.is("Constant")) {
			release(now);
		} else if (now >= pulseEnds) {
			flush();
			pulseEnds = now + holdLength();
		}
	}

	private void release(long now) {
		List<Packet<?>> out = new ArrayList<>();
		synchronized (held) {
			while (!held.isEmpty() && held.peekFirst().releaseAt() <= now) {
				out.add(held.pollFirst().packet());
			}
		}
		send(out);
	}

	private void flush() {
		List<Packet<?>> out;
		synchronized (held) {
			out = new ArrayList<>(held.size());
			for (Held h : held) {
				out.add(h.packet());
			}
			held.clear();
		}
		send(out);
	}

	private void send(List<Packet<?>> out) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (out.isEmpty() || player == null || player.connection == null) {
			return;
		}
		flushing = true;
		try {
			for (Packet<?> p : out) {
				if (p instanceof ServerboundMovePlayerPacket move && move.hasPosition()) {
					serverPos = new Vec3(move.getX(0), move.getY(0), move.getZ(0));
				}
				player.connection.send(p);
			}
		} finally {
			flushing = false;
		}
	}

	@Override
	protected void onEnable() {
		LocalPlayer player = Minecraft.getInstance().player;
		serverPos = player == null ? null : player.position();
		pulseEnds = System.currentTimeMillis() + holdLength();
	}

	@Override
	protected void onDisable() {
		flush();
		serverPos = null;
	}

	public void collect(List<WorldEsp.Box> out) {
		LocalPlayer player = Minecraft.getInstance().player;
		Vec3 at = serverPos;
		if (!isEnabled() || !render.get() || at == null || player == null) {
			return;
		}
		boolean waiting;
		synchronized (held) {
			waiting = !held.isEmpty();
		}
		if (!waiting || at.distanceToSqr(player.position()) < 0.01) {
			return;
		}
		int c = color.get();
		AABB box = player.getBoundingBox().move(at.subtract(player.position()));
		out.add(new WorldEsp.Box(box, 0xFF000000 | (c & 0xFFFFFF), (40 << 24) | (c & 0xFFFFFF), 0.01f));
	}
}
