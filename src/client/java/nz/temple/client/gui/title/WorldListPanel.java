package nz.temple.client.gui.title;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelSummary;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static nz.temple.client.gui.title.TitleCanvas.cap;
import static nz.temple.client.gui.title.TitleCanvas.ellipsize;
import static nz.temple.client.gui.title.TitleCanvas.fade;

public final class WorldListPanel implements PanelContent {
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ROOT);

	private final TitleCanvas c;
	private final Screen owner;
	private final Minecraft minecraft = Minecraft.getInstance();
	private List<LevelSummary> worlds;
	private boolean worldsLoading;
	private final Map<String, FaviconTexture> worldIcons = new HashMap<>();

	public WorldListPanel(TitleCanvas c, Screen owner) {
		this.c = c;
		this.owner = owner;
	}

	@Override
	public String title() {
		return "Singleplayer";
	}

	@Override
	public String subtitle() {
		int count = rows();
		return worldsLoading ? "Loading worlds…" : count + (count == 1 ? " world" : " worlds");
	}

	@Override
	public int rows() {
		return worlds == null ? 0 : worlds.size();
	}

	@Override
	public String emptyText() {
		return worldsLoading ? "" : "No worlds yet. Create one to get started.";
	}

	@Override
	public String rowKey(int index) {
		return "world:" + index;
	}

	@Override
	public String primaryLabel() {
		return "Play world";
	}

	@Override
	public String hint() {
		return "Double-click a world to play";
	}

	@Override
	public List<HeaderAction> headerActions() {
		return List.of(
				new HeaderAction("Folder", Icons.Icon.FOLDER, () -> nz.temple.client.compat.Platform.openPath(minecraft.getLevelSource().getBaseDir()), false),
				new HeaderAction("Create world", Icons.Icon.PLUS, () -> CreateWorldScreen.openFresh(minecraft, () -> minecraft.gui.setScreen(owner)), true));
	}

	@Override
	public void drawRow(Ui ui, GuiGraphicsExtractor g, int index, float x, float y, float w, float h, float alpha) {
		worldRow(ui, g, worlds.get(index), x, y, w, h, alpha);
	}

	@Override
	public void activate(int index) {
		if (worlds != null && index >= 0 && index < worlds.size()) {
			LevelSummary world = worlds.get(index);
			if (world.primaryActionActive()) {
				minecraft.createWorldOpenFlows().openWorld(world.getLevelId(), () -> minecraft.gui.setScreen(owner));
			}
		}
	}

	@Override
	public void edit(int index) {
		if (worlds != null && index >= 0 && index < worlds.size()) {
			String id = worlds.get(index).getLevelId();
			try {
				var access = minecraft.getLevelSource().validateAndCreateAccess(id);
				minecraft.gui.setScreen(EditWorldScreen.create(minecraft, access, result -> {
					access.safeClose();
					minecraft.gui.setScreen(owner);
				}));
			} catch (Exception e) {
				net.minecraft.client.gui.components.toasts.SystemToast.onWorldAccessFailure(minecraft, id);
			}
		}
	}

	@Override
	public void delete(int index, Runnable deleted) {
		if (worlds != null && index >= 0 && index < worlds.size()) {
			LevelSummary world = worlds.get(index);
			minecraft.gui.setScreen(new ConfirmScreen(ok -> {
				if (ok) {
					try (var access = minecraft.getLevelSource().createAccess(world.getLevelId())) {
						access.deleteLevel();
					} catch (Exception e) {
						net.minecraft.client.gui.components.toasts.SystemToast.onWorldDeleteFailure(minecraft, world.getLevelId());
					}
					deleted.run();
					load();
				}
				minecraft.gui.setScreen(owner);
			}, Component.translatable("selectWorld.deleteQuestion"), Component.translatable("selectWorld.deleteWarning", world.getLevelName()),
					Component.translatable("selectWorld.deleteButton"), CommonComponents.GUI_CANCEL));
		}
	}

	@Override
	public void load() {
		worldsLoading = true;
		close();
		try {
			var candidates = minecraft.getLevelSource().findLevelCandidates();
			minecraft.getLevelSource().loadLevelSummaries(candidates).whenComplete((list, error) -> minecraft.execute(() -> {
				worldsLoading = false;
				List<LevelSummary> sorted = new ArrayList<>(list == null ? List.of() : list);
				sorted.sort(null);
				worlds = sorted;
			}));
		} catch (Exception e) {
			worldsLoading = false;
			worlds = List.of();
		}
	}

	@Override
	public void close() {
		worldIcons.values().forEach(FaviconTexture::close);
		worldIcons.clear();
	}

	private void worldRow(Ui ui, GuiGraphicsExtractor g, LevelSummary world, float x, float y, float w, float h, float alpha) {
		float s = c.s();
		float icon = 34;
		float ix = x + 8;
		float iy = y + (h - icon) / 2;
		FaviconTexture tex = worldIcons.computeIfAbsent(world.getLevelId(), id -> {
			FaviconTexture t = FaviconTexture.forWorld(minecraft.getTextureManager(), id);
			Path file = world.getIcon();
			if (file != null && Files.isRegularFile(file)) {
				try (InputStream in = Files.newInputStream(file)) {
					t.upload(NativeImage.read(in));
				} catch (Throwable ignored) {
					t.clear();
				}
			}
			return t;
		});
		Path file = world.getIcon();
		boolean hasIcon = file != null && Files.isRegularFile(file);
		c.blitIcon(g, hasIcon ? tex.textureLocation() : null, ix, iy, icon, alpha, Icons.Icon.MOUNTAIN);
		float tx = ix + icon + 10;
		float right = x + w - 12;
		c.label(ellipsize(ui, world.getLevelName(), Fonts.SEMIBOLD, 11, right - tx - 120), tx, y + 15, 11, Theme.TEXT, Fonts.SEMIBOLD);
		String mode = world.isHardcore() ? "Hardcore" : cap(world.getGameMode().getName());
		String detail = mode + (world.hasCommands() ? ", cheats" : "") + "  ·  " + world.getWorldVersionName().getString();
		c.label(ellipsize(ui, detail, Fonts.MEDIUM, 9, right - tx - 20), tx, y + 29, 9, Theme.WHITE_A6, Fonts.MEDIUM);
		c.label(world.getLevelId(), tx, y + 40, 8, Theme.TEXT_WHISPER, Fonts.MEDIUM);
		long played = world.getLastPlayed();
		if (played > 0) {
			String when = DATE.format(Instant.ofEpochMilli(played).atZone(ZoneId.systemDefault()));
			float ww = ui.textWidth(when, Fonts.MEDIUM, 8.5f);
			c.label(when, right - ww, y + 15, 8.5f, Theme.TEXT_PALE, Fonts.MEDIUM);
			Icons.draw(g, Icons.Icon.CLOCK, (right - ww - 9) * s, (y + 15) * s, 9.5f * s, fade(Theme.TEXT_GHOST, alpha));
		}
		if (!world.primaryActionActive()) {
			String why = world.getInfo().getString();
			float ww = ui.textWidth(why, Fonts.MEDIUM, 8.5f);
			c.label(ellipsize(ui, why, Fonts.MEDIUM, 8.5f, 200), right - Math.min(200, ww), y + 36, 8.5f, Theme.ORANGE, Fonts.MEDIUM);
		}
	}
}
