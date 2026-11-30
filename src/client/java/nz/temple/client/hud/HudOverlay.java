package nz.temple.client.hud;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import nz.temple.TempleNz;
import nz.temple.anim.Spring;
import nz.temple.client.gui.TempleScreen;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Projection;
import nz.temple.client.render.UiScale;
import nz.temple.client.render.Ui;
import nz.temple.config.ConfigManager;
import nz.temple.module.ModuleManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

public final class HudOverlay {
	private static volatile float bottomLeftTop = Float.MAX_VALUE;

	private final Ui ui;
	private final HudModule settings;
	private final Notifications notifications;
	private final HudLayout layout = new HudLayout();
	private final HudContext ctx;
	private final TargetWidget target;
	private final BlockInfoWidget blockInfo;
	private final HudWidget staff;
	private final List<HudWidget> widgets = new ArrayList<>();
	private final HudHandles handles;
	private final Map<String, String> titles;
	private final List<Spring> springs = new ArrayList<>();
	private long lastNanos = System.nanoTime();

	public HudOverlay(Ui ui, ModuleManager modules, HudModule settings, Notifications notifications) {
		this.ui = ui;
		this.settings = settings;
		this.notifications = notifications;
		this.ctx = new HudContext(ui, modules, settings, layout);
		this.target = new TargetWidget(ctx);
		this.blockInfo = new BlockInfoWidget(ctx);
		this.staff = new StaffWidget(ctx);
		widgets.add(new ModuleListWidget(ctx));
		widgets.add(target);
		widgets.add(blockInfo);
		widgets.add(new WatermarkWidget(ctx));
		widgets.add(new KeybindsWidget(ctx));
		widgets.add(new PotionsWidget(ctx));
		widgets.add(new ArmorWidget(ctx));
		widgets.add(new InfoWidget(ctx));
		widgets.add(staff);
		widgets.add(new MusicWidget(ctx));
		widgets.add(new RegionWidget(ctx));
		widgets.add(new SpeedGraphWidget(ctx));
		widgets.add(new ElytraWidget(ctx));
		widgets.add(new EnemiesWidget(ctx, target));
		widgets.add(new MinimapWidget(ctx));
		Map<String, String> titles = new LinkedHashMap<>();
		for (HudWidget widget : widgets) {
			titles.put(widget.id(), widget.title());
		}
		this.handles = new HudHandles(ui, layout, titles);
		this.titles = titles;
	}

	public void register() {
		HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "glass_layer"), layer("glass_layer", (g, delta) -> {
			var screen = Minecraft.getInstance().gui.screen();
			if (screen == null || !nz.temple.client.render.GlassButtons.enabled()
					|| screen instanceof net.minecraft.client.gui.screens.ChatScreen
					|| (screen instanceof TempleScreen || screen instanceof nz.temple.client.gui.SimpleScreen)
							&& Minecraft.getInstance().level != null) {
				ui.glassRenderer().placeLayer(g);
			}
		}));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "overlay"), layer("overlay", this::extract));
	}

	private static HudElement layer(String name, HudElement element) {
		return nz.temple.client.render.streamproof.StreamproofRenderer.hud(name, element);
	}

	public void setTargetSource(Supplier<TargetInfo> source) {
		target.setSource(source);
	}

	public void setStaffSource(Supplier<? extends List<?>> source, BooleanSupplier showEmpty, BooleanSupplier enabled) {
		StaffWidget.bind(staff, source, showEmpty, enabled);
	}

	public void setBlockSource(Function<Boolean, BlockInfo> source) {
		blockInfo.setSource(source);
	}

	public void setEntitySource(Supplier<LivingEntity> source) {
		target.setEntitySource(source);
	}

	public void setFriends(nz.temple.social.FriendManager friends) {
		ctx.setFriends(friends);
	}

	public void setConfig(ConfigManager config) {
		layout.setConfig(config);
	}

	public void setProjection(Projection projection) {
		ctx.setProjection(projection);
	}

	public boolean press(double mx, double my) {
		return layout.press(mx, my);
	}

	public void drag(double mx, double my) {
		layout.drag(mx, my);
	}

	public void release() {
		layout.release();
	}

	public boolean scroll(double mx, double my, double amount) {
		return layout.scroll(mx, my, amount);
	}

	public void resize(String id, float step) {
		layout.resize(id, step);
	}

	public String widgetAt(double mx, double my) {
		return layout.widgetAt(mx, my);
	}

	public void resetLayout() {
		layout.reset(titles.keySet());
	}

	public static boolean editing() {
		return Minecraft.getInstance().gui.screen() instanceof TempleScreen screen && screen.isEditingHud();
	}

	public static float chatLift(int guiHeight) {
		Minecraft mc = Minecraft.getInstance();
		if (bottomLeftTop == Float.MAX_VALUE || mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen) {
			return 0;
		}
		return Math.max(0, (guiHeight - 40) - (bottomLeftTop - 4));
	}

	private void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		long now = System.nanoTime();
		double elapsed = Math.min((now - lastNanos) / 1e9, 0.5);
		lastNanos = now;
		Minecraft mc = Minecraft.getInstance();
		ctx.begin(g, delta, elapsed, settings.hudScale.getFloat() / 100f * UiScale.factor());

		springs.clear();
		for (HudWidget widget : widgets) {
			ctx.use(widget);
			widget.update(ctx);
			widget.springs(springs);
		}
		springs.addAll(notifications.springs());
		ctx.updateLight(mc, (float) elapsed);
		Spring.advance(elapsed, springs);
		for (HudWidget widget : widgets) {
			widget.settled();
		}

		ui.begin(g);
		var screen = mc.gui.screen();
		if (screen != null && !(screen instanceof net.minecraft.client.gui.screens.ChatScreen) && !editing()) {
			notifications.render(ui);
			return;
		}
		ui.masking(screen instanceof TempleScreen);
		for (HudWidget widget : widgets) {
			if (widget == target) {
				notifications.render(ui);
			}
			if (widget.needsPlayer() && mc.player == null) {
				continue;
			}
			ctx.use(widget);
			if (widget.wanted(ctx)) {
				widget.draw(ctx);
			}
		}
		float chatRight = (float) (net.minecraft.client.gui.components.ChatComponent.getWidth(mc.options.chatWidth().get()) * mc.options.chatScale().get()) + 8;
		bottomLeftTop = layout.topInCorner(chatRight, g.guiHeight());
		if (editing()) {
			handles.draw(g, mc);
		}
	}
}
