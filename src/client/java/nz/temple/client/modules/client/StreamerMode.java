package nz.temple.client.modules.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import nz.temple.client.TempleNzClient;
import nz.temple.event.ChatSendEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;
import nz.temple.setting.TextSetting;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class StreamerMode extends Module {
	private static final Pattern NUMBER = Pattern.compile("-?\\d{2,8}");

	private final ModeSetting coords;
	private final BoolSetting f3;
	private final BoolSetting alerts;
	private final BoolSetting chat;
	private final NumberSetting chatSlack;
	private final BoolSetting server;
	private final BoolSetting name;
	private final TextSetting alias;
	private final BoolSetting inventory;
	private final BoolSetting hotbar;
	private final BoolSetting scoreboard;
	private int offsetX;
	private int offsetZ;

	public StreamerMode() {
		super("Streamer Mode", Category.CLIENT, "Hides what a stream or screenshot could give away: coordinates in the HUD, F3, map and waypoints, chat "
						+ "messages that would reveal your position, the server address, and optionally your name, inventory, "
						+ "hotbar and the scoreboard.");
		coords = add(new ModeSetting("Coordinates", List.of("Hidden", "Fake offset", "Shown"), "Hidden")
				.describe("Hidden replaces coordinates with dashes. Fake offset shows coordinates shifted by a random amount that changes "
						+ "each time Streamer Mode is enabled. Shown leaves them visible."));
		f3 = add(new BoolSetting("Hide F3 position", true)
				.describe("Removes position, chunk and targeted block lines from the F3 screen."));
		alerts = add(new BoolSetting("Hide in alerts", true)
				.describe("Replaces coordinates in alerts and messages (stash finds, Chunk Finder, Sus Chunk Finder, pearl landings, copied coordinates, "
						+ "disconnect reasons) with \"hidden by Streamer Mode\". Turn off to show them."));
		group();
		chat = add(new BoolSetting("Block coords in chat", true)
				.describe("Blocks chat messages and commands that contain your coordinates (Overworld or Nether)."));
		chatSlack = add(new NumberSetting("Counts as yours within", 200, 10, 2000, 10, " b")
				.describe("How close a number must be to your real X or Z to count as your coordinates.")
				.visibleWhen(chat::get));
		group();
		server = add(new BoolSetting("Hide server address", true)
				.describe("Shows \"hidden\" instead of server addresses in Temple's server list, map and player history."));
		name = add(new BoolSetting("Hide my name", false)
				.describe("Replaces your name in chat, the tab list, sidebar, nametags and HUD."));
		alias = add(new TextSetting("Shown name", "Player", 16, "Player").describe("The name shown in place of yours.")
				.visibleWhen(name::get));
		group();
		inventory = add(new BoolSetting("Hide inventory", false)
				.describe("Your inventory, armor and offhand slots show as empty in every container screen, with no tooltips."));
		hotbar = add(new BoolSetting("Hide hotbar", false)
				.describe("Your hotbar and offhand items are not drawn on the HUD."));
		scoreboard = add(new BoolSetting("Hide scoreboard", false)
				.describe("Hides the scoreboard sidebar on the right of the screen."));
		name.addListener(this::refreshName);
		alias.addListener(this::refreshName);
		addToggleListener(m -> refreshName());
		on(ChatSendEvent.class, e -> {
			if (!allow(e.line())) {
				e.cancel();
			}
		});
	}

	@Override
	protected void onEnable() {
		ThreadLocalRandom r = ThreadLocalRandom.current();
		offsetX = (r.nextBoolean() ? 1 : -1) * r.nextInt(20_000, 400_000);
		offsetZ = (r.nextBoolean() ? 1 : -1) * r.nextInt(20_000, 400_000);
	}

	private static StreamerMode active() {
		StreamerMode m = TempleNzClient.module(StreamerMode.class);
		return m != null && m.isEnabled() ? m : null;
	}

	private static StreamerMode hiding() {
		StreamerMode m = active();
		return m != null && !m.coords.is("Shown") ? m : null;
	}

	public static boolean hidesCoords() {
		return hiding() != null;
	}

	public static boolean hidesF3() {
		StreamerMode m = active();
		return m != null && m.f3.get();
	}

	public static String xyz(int x, int y, int z) {
		StreamerMode m = hiding();
		if (m == null) {
			return x + ", " + y + ", " + z;
		}
		if (m.coords.is("Fake offset")) {
			return (x + m.offsetX) + ", " + y + ", " + (z + m.offsetZ);
		}
		return "-, -, -";
	}

	public static String xz(int x, int z) {
		StreamerMode m = hiding();
		if (m == null) {
			return x + ", " + z;
		}
		if (m.coords.is("Fake offset")) {
			return (x + m.offsetX) + ", " + (z + m.offsetZ);
		}
		return "-, -";
	}

	public static String x(int x) {
		StreamerMode m = hiding();
		return m == null ? Integer.toString(x) : m.coords.is("Fake offset") ? Integer.toString(x + m.offsetX) : "-";
	}

	public static String z(int z) {
		StreamerMode m = hiding();
		return m == null ? Integer.toString(z) : m.coords.is("Fake offset") ? Integer.toString(z + m.offsetZ) : "-";
	}

	public static String alert(int x, int y, int z) {
		return hidesAlerts() ? HIDDEN : x + ", " + y + ", " + z;
	}

	public static String alert(int x, int z) {
		return hidesAlerts() ? HIDDEN : x + ", " + z;
	}

	public static final String HIDDEN = "hidden by Streamer Mode";

	public static boolean hidesAlerts() {
		StreamerMode m = active();
		return m != null && m.alerts.get();
	}

	private static volatile boolean nameActive;
	private static volatile String shownName = "";

	private void refreshName() {
		String shown = isEnabled() && name.get() && !alias.get().isBlank() ? alias.get() : null;
		shownName = shown == null ? "" : shown;
		nameActive = shown != null;
	}

	public static boolean hidesSlot(Slot slot) {
		StreamerMode m = active();
		return m != null && m.inventory.get() && slot != null && slot.container instanceof Inventory;
	}

	public static boolean hidesCarried() {
		StreamerMode m = active();
		return m != null && m.inventory.get();
	}

	public static boolean hidesHotbar() {
		StreamerMode m = active();
		return m != null && m.hotbar.get();
	}

	public static boolean hidesScoreboard() {
		StreamerMode m = active();
		return m != null && m.scoreboard.get();
	}

	public static boolean namesHidden() {
		return nameActive;
	}

	public static String nameToHide() {
		if (!nameActive) {
			return null;
		}
		var user = Minecraft.getInstance().getUser();
		String real = user == null ? null : user.getName();
		return real == null || real.length() < 2 ? null : real;
	}

	public static String shownName() {
		return shownName;
	}

	public static nz.temple.ui.TextSwap swapName(String text) {
		String real = text == null || text.isEmpty() ? null : nameToHide();
		if (real == null || !text.contains(real)) {
			return null;
		}
		return nz.temple.ui.TextSwap.of(text, nz.temple.ui.TextSwap.occurrences(text, real, shownName));
	}

	public static String replaceName(String text) {
		String real = text == null || text.isEmpty() ? null : nameToHide();
		return real == null || !text.contains(real) ? text : text.replace(real, shownName);
	}

	public static String serverAddress(String address) {
		StreamerMode m = active();
		return m != null && m.server.get() ? "hidden" : address;
	}

	public static String myName(String real) {
		return nameActive ? shownName : real;
	}

	private boolean allow(String message) {
		if (!chat.get() || message.startsWith(".")) {
			return true;
		}
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !leaks(message, player)) {
			return true;
		}
		String shown = message.length() > 40 ? message.substring(0, 40) + "…" : message;
		nz.temple.client.compat.Players.message(player, net.minecraft.network.chat.Component.literal(
				"§8[§bTemple§8] §fStreamer Mode §7stopped a message with your coordinates: §f" + shown));
		if (TempleNzClient.notifications() != null) {
			TempleNzClient.notifications().error("Message not sent", "it contained your coordinates");
		}
		return false;
	}

	private boolean leaks(String message, LocalPlayer player) {
		double slack = chatSlack.get();
		boolean nether = player.level().dimension() == net.minecraft.world.level.Level.NETHER;
		double[] xs = {player.getX(), nether ? player.getX() * 8 : player.getX() / 8};
		double[] zs = {player.getZ(), nether ? player.getZ() * 8 : player.getZ() / 8};
		Matcher m = NUMBER.matcher(message.toLowerCase(Locale.ROOT).replace(",", " "));
		while (m.find()) {
			long n;
			try {
				n = Long.parseLong(m.group());
			} catch (NumberFormatException e) {
				continue;
			}
			if (Math.abs(n) < 100 && Math.abs(player.getX()) > 300 && Math.abs(player.getZ()) > 300) {
				continue;
			}
			for (int i = 0; i < 2; i++) {
				if (Math.abs(n - xs[i]) <= slack * (i == 0 ? 1 : 0.125) || Math.abs(n - zs[i]) <= slack * (i == 0 ? 1 : 0.125)) {
					return true;
				}
			}
		}
		return false;
	}
}
