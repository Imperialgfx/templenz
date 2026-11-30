package nz.temple.client.gui.title;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.util.FormattedCharSequence;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static nz.temple.client.gui.title.TitleCanvas.ellipsize;
import static nz.temple.client.gui.title.TitleCanvas.fade;

public final class ServerListPanel implements PanelContent {
	private static final ExecutorService PINGS = Executors.newFixedThreadPool(4, r -> {
		Thread t = new Thread(r, "Temple.nz server ping");
		t.setDaemon(true);
		return t;
	});

	private final TitleCanvas c;
	private final Screen owner;
	private final Minecraft minecraft = Minecraft.getInstance();
	private ServerList servers;
	private final ServerStatusPinger pinger = new ServerStatusPinger();
	private final Map<ServerData, FaviconTexture> serverIcons = new HashMap<>();
	private final Map<ServerData, byte[]> serverIconBytes = new HashMap<>();
	private ServerData editing;

	public ServerListPanel(TitleCanvas c, Screen owner) {
		this.c = c;
		this.owner = owner;
	}

	public void tick() {
		pinger.tick();
	}

	public void removed() {
		pinger.removeAll();
		close();
	}

	public int indexOf(String ip) {
		int index = -1;
		for (int i = 0; servers != null && i < servers.size(); i++) {
			if (servers.get(i).ip.equals(ip)) {
				index = i;
			}
		}
		return index;
	}

	@Override
	public String title() {
		return "Multiplayer";
	}

	@Override
	public String subtitle() {
		int count = rows();
		return count + (count == 1 ? " server" : " servers");
	}

	@Override
	public int rows() {
		return servers == null ? 0 : servers.size();
	}

	@Override
	public String emptyText() {
		return "No servers yet. Add one to get started.";
	}

	@Override
	public String rowKey(int index) {
		return "server:" + index;
	}

	@Override
	public String primaryLabel() {
		return "Join server";
	}

	@Override
	public String hint() {
		return "Double-click a server to join";
	}

	@Override
	public List<HeaderAction> headerActions() {
		return List.of(new HeaderAction("Refresh", Icons.Icon.REFRESH, this::load, false),
				new HeaderAction("Direct", Icons.Icon.LINK, this::directConnect, false),
				new HeaderAction("Add server", Icons.Icon.PLUS, this::addServer, true));
	}

	@Override
	public boolean refreshable() {
		return true;
	}

	@Override
	public void drawRow(Ui ui, GuiGraphicsExtractor g, int index, float x, float y, float w, float h, float alpha) {
		serverRow(ui, g, servers.get(index), x, y, w, h, alpha);
	}

	@Override
	public void activate(int index) {
		if (servers != null && index >= 0 && index < servers.size()) {
			ServerData data = servers.get(index);
			ConnectScreen.startConnecting(owner, minecraft, ServerAddress.parseString(data.ip), data, false, null);
		}
	}

	@Override
	public void edit(int index) {
		if (servers != null && index >= 0 && index < servers.size()) {
			ServerData current = servers.get(index);
			editing = new ServerData(current.name, current.ip, ServerData.Type.OTHER);
			editing.copyFrom(current);
			minecraft.gui.setScreen(new ManageServerScreen(owner, Component.translatable("manageServer.edit.title"), ok -> {
				if (ok) {
					current.name = editing.name;
					current.ip = editing.ip;
					current.copyFrom(editing);
					servers.save();
				}
				minecraft.gui.setScreen(owner);
			}, editing));
		}
	}

	@Override
	public void delete(int index, Runnable deleted) {
		if (servers != null && index >= 0 && index < servers.size()) {
			ServerData data = servers.get(index);
			minecraft.gui.setScreen(new ConfirmScreen(ok -> {
				if (ok) {
					servers.remove(data);
					servers.save();
					deleted.run();
				}
				minecraft.gui.setScreen(owner);
			}, Component.translatable("selectServer.deleteQuestion"), Component.translatable("selectServer.deleteWarning", data.name),
					Component.translatable("selectServer.deleteButton"), CommonComponents.GUI_CANCEL));
		}
	}

	private void addServer() {
		editing = new ServerData("", "", ServerData.Type.OTHER);
		minecraft.gui.setScreen(new ManageServerScreen(owner, Component.translatable("manageServer.add.title"), ok -> {
			if (ok) {
				ServerData hidden = servers.unhide(editing.ip);
				if (hidden != null) {
					hidden.copyNameIconFrom(editing);
				} else {
					servers.add(editing, false);
				}
				servers.save();
			}
			minecraft.gui.setScreen(owner);
		}, editing));
	}

	private void directConnect() {
		editing = new ServerData(net.minecraft.client.resources.language.I18n.get("selectServer.defaultName"), "", ServerData.Type.OTHER);
		minecraft.gui.setScreen(new DirectJoinServerScreen(owner, ok -> {
			if (ok) {
				ServerData known = servers.get(editing.ip);
				if (known == null) {
					servers.add(editing, true);
					servers.save();
					known = editing;
				}
				ConnectScreen.startConnecting(owner, minecraft, ServerAddress.parseString(known.ip), known, false, null);
			} else {
				minecraft.gui.setScreen(owner);
			}
		}, editing));
	}

	@Override
	public void load() {
		pinger.removeAll();
		close();
		servers = new ServerList(minecraft);
		servers.load();
		for (int i = 0; i < servers.size(); i++) {
			ping(servers.get(i));
		}
	}

	private void ping(ServerData data) {
		data.setState(ServerData.State.PINGING);
		data.motd = CommonComponents.EMPTY;
		data.status = CommonComponents.EMPTY;
		PINGS.submit(() -> {
			try {
				pinger.pingServer(data, () -> { }, () -> data.setState(
						data.protocol == SharedConstants.getCurrentVersion().protocolVersion() ? ServerData.State.SUCCESSFUL : ServerData.State.INCOMPATIBLE),
						EventLoopGroupHolder.remote(minecraft.options.useNativeTransport()));
			} catch (java.net.UnknownHostException e) {
				data.setState(ServerData.State.UNREACHABLE);
				data.motd = Component.translatable("multiplayer.status.cannot_resolve").withColor(Theme.RED_SOFT);
			} catch (Exception e) {
				data.setState(ServerData.State.UNREACHABLE);
				data.motd = Component.translatable("multiplayer.status.cannot_connect").withColor(Theme.RED_SOFT);
			}
		});
	}

	@Override
	public void close() {
		serverIcons.values().forEach(FaviconTexture::close);
		serverIcons.clear();
		serverIconBytes.clear();
	}

	private void serverRow(Ui ui, GuiGraphicsExtractor g, ServerData data, float x, float y, float w, float h, float alpha) {
		float s = c.s();
		Minecraft minecraft = Minecraft.getInstance();
		Font font = minecraft.font;
		float icon = 34;
		float ix = x + 8;
		float iy = y + (h - icon) / 2;
		FaviconTexture tex = serverIcons.computeIfAbsent(data, d -> FaviconTexture.forServer(minecraft.getTextureManager(), d.ip));
		byte[] bytes = data.getIconBytes();
		if (!Arrays.equals(bytes, serverIconBytes.get(data))) {
			serverIconBytes.put(data, bytes);
			try {
				if (bytes == null) {
					tex.clear();
				} else {
					tex.upload(NativeImage.read(bytes));
				}
			} catch (Throwable ignored) {
				data.setIconBytes(null);
				tex.clear();
			}
		}
		c.blitIcon(g, bytes != null ? tex.textureLocation() : null, ix, iy, icon, alpha, Icons.Icon.SERVER);
		float tx = ix + icon + 10;
		float right = x + w - 12;
		c.label(ellipsize(ui, data.name, Fonts.SEMIBOLD, 11, right - tx - 110), tx, y + 14, 11, Theme.TEXT, Fonts.SEMIBOLD);
		Component motd = data.motd == null ? CommonComponents.EMPTY : data.motd;
		boolean waiting = (data.state() == ServerData.State.PINGING || data.state() == ServerData.State.INITIAL) && motd.getString().isEmpty();
		if (waiting) {
			motd = Component.literal("Pinging…").withColor(Theme.TEXT_FAINT);
		}
		List<FormattedCharSequence> lines = font.split(motd, (int) ((right - tx - 70) / 0.85f));
		var pose = g.pose();
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			pose.pushMatrix();
			pose.translate(tx * s, (y + 26 + i * 9.5f) * s);
			pose.scale(0.85f * s, 0.85f * s);
			g.text(font, lines.get(i), 0, 0, fade(Theme.WHITE_D9, alpha), false);
			pose.popMatrix();
		}
		String players = data.players == null ? "" : data.players.online() + " / " + data.players.max();
		float pw = ui.textWidth(players, Fonts.MEDIUM, 9);
		if (!players.isEmpty()) {
			c.label(players, right - pw, y + 15, 9, Theme.TEXT_QUIET, Fonts.MEDIUM);
			Icons.draw(g, Icons.Icon.USERS, (right - pw - 9) * s, (y + 15) * s, 10 * s, fade(Theme.TEXT_FAINT, alpha));
		}
		int bars = 0;
		int barColour = Theme.GREY;
		String ping = "";
		switch (data.state()) {
			case SUCCESSFUL -> {
				bars = data.ping < 60 ? 5 : data.ping < 120 ? 4 : data.ping < 220 ? 3 : data.ping < 400 ? 2 : 1;
				barColour = bars >= 4 ? Theme.GREEN : bars == 3 ? Theme.YELLOW : Theme.ORANGE;
				ping = data.ping + " ms";
			}
			case INCOMPATIBLE -> {
				ping = data.version.getString();
				barColour = Theme.RED;
			}
			case UNREACHABLE -> {
				ping = "Offline";
				barColour = Theme.RED;
			}
			default -> {
				if (waiting) {
					bars = (int) (c.time() * 6) % 6;
				} else {
					ping = "Offline";
					barColour = Theme.RED;
				}
			}
		}
		float bx = right - 22;
		for (int i = 0; i < 5; i++) {
			float bh = 3 + i * 2;
			boolean lit = i < bars;
			ui.fill(bx + i * 4.5f, y + 40 - bh, 3, bh, 1, lit ? barColour : Theme.WELL_HOVER);
		}
		if (!ping.isEmpty()) {
			float qw = ui.textWidth(ping, Fonts.MEDIUM, 8.5f);
			c.label(ping, bx - 6 - qw, y + 36, 8.5f, Theme.TEXT_FAINT, Fonts.MEDIUM);
		}
	}
}
