package nz.temple.client.render.streamproof;

import nz.temple.client.compat.Gpu;
import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPassDescriptor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.pip.GuiBannerResultRenderer;
import net.minecraft.client.gui.render.pip.GuiBookModelRenderer;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import net.minecraft.client.gui.render.pip.GuiProfilerChartRenderer;
import net.minecraft.client.gui.render.pip.GuiSkinRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import nz.temple.TempleNz;
import nz.temple.client.TempleNzClient;
import nz.temple.client.mixin.GameRendererTargetAccessor;
import nz.temple.client.mixin.GuiStateAccessor;
import nz.temple.client.modules.client.Streamproof;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

public final class StreamproofRenderer {
	private static final Logger LOGGER = LoggerFactory.getLogger(TempleNz.NAME + "/streamproof");
	private static final int SLOTS = 3;
	//? if >=26 {
	private static final boolean BORDERLESS = true;
	//?} else {
	/*private static final boolean BORDERLESS = false;
	*///?}
	private static final Set<Object> HIDDEN_WIDGETS = Collections.newSetFromMap(new WeakHashMap<>());

	private static boolean frame;
	private static boolean cleanPass;
	private static boolean recording;
	private static boolean replaying;
	private static boolean worldCaptured;
	private static boolean overlayShown;
	private static boolean warnedFullscreen;
	private static boolean overlayBlocked;
	private static boolean triedBorderless;

	private static TextureTarget clean;
	private static GuiRenderState cleanState;
	private static GuiRenderer cleanGui;
	private static OverlayWindow overlay;
	private static final Slot[] slots = new Slot[SLOTS];
	private static com.mojang.blaze3d.pipeline.RenderPipeline bgraPipeline;
	private static GpuTexture bgra;
	private static GpuTextureView bgraView;
	private static boolean bgraFailed;

	private StreamproofRenderer() {
	}

	public static boolean cleanPass() {
		return cleanPass;
	}

	public static <T> T hideFromRecording(T widget) {
		HIDDEN_WIDGETS.add(widget);
		return widget;
	}

	public static boolean hiddenWidget(Object widget) {
		return cleanPass && HIDDEN_WIDGETS.contains(widget);
	}

	public static boolean hiddenScreen(Screen screen) {
		return cleanPass && screen != null && OURS.get(screen.getClass());
	}

	private static final net.minecraft.network.chat.Component HINT = net.minecraft.network.chat.Component.literal(
			"Press F11 to leave fullscreen");

	public static void hiddenScreenHint(GuiGraphicsExtractor g) {
		if (!overlayBlocked) {
			return;
		}
		net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
		int w = font.width(HINT);
		int x = (g.guiWidth() - w) / 2;
		int y = g.guiHeight() / 2 - font.lineHeight / 2;
		g.fill(x - 6, y - 5, x + w + 6, y + font.lineHeight + 4, 0xB0000000);
		g.text(font, HINT, x, y, 0xFFFFFFFF, false);
	}

	private static final ClassValue<Boolean> OURS = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> type) {
			if (type.getName().startsWith("nz.temple.")) {
				return true;
			}
			String home = codeSource(TempleNzClient.class);
			return home != null && home.equals(codeSource(type));
		}
	};

	private static @Nullable String codeSource(Class<?> type) {
		var domain = type.getProtectionDomain();
		var source = domain == null ? null : domain.getCodeSource();
		return source == null || source.getLocation() == null ? null : source.getLocation().toString();
	}

	public static void extract(net.minecraft.client.gui.Gui gui, Runnable extract) {
		frame = decide();
		worldCaptured = false;
		if (frame) {
			GuiStateAccessor accessor = (GuiStateAccessor) gui;
			GuiRenderState real = accessor.templenz$state();
			if (cleanState == null) {
				cleanState = new GuiRenderState();
			}
			accessor.templenz$setState(cleanState);
			cleanPass = true;
			try {
				extract.run();
			} catch (RuntimeException e) {
				fail("could not build the recording's HUD", e);
			} finally {
				cleanPass = false;
				accessor.templenz$setState(real);
			}
		}
		extract.run();
	}

	//? if <26 {
	/*
	public static void extractClean(net.minecraft.client.DeltaTracker delta) {
		frame = decide();
		worldCaptured = false;
		if (!frame) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (cleanState == null) {
			cleanState = new GuiRenderState();
		}
		cleanState.reset();
		int mouseX = (int) mc.mouseHandler.getScaledXPos(mc.getWindow());
		int mouseY = (int) mc.mouseHandler.getScaledYPos(mc.getWindow());
		float partial = delta.getGameTimeDeltaTicks();
		cleanPass = true;
		try {
			var graphics = new net.minecraft.client.gui.GuiGraphics(mc, cleanState, mouseX, mouseY);
			if (mc.level != null) {
				mc.gui.render(graphics, delta);
			}
			if (mc.getOverlay() != null) {
				mc.getOverlay().render(graphics, mouseX, mouseY, partial);
			} else if (mc.screen != null && !hiddenScreen(mc.screen)) {
				mc.screen.renderWithTooltipAndSubtitles(graphics, mouseX, mouseY, partial);
			} else if (mc.screen != null) {
				hiddenScreenHint(graphics);
			}
			mc.getToastManager().render(graphics);
		} catch (RuntimeException e) {
			fail("could not build the recording's HUD", e);
		} finally {
			cleanPass = false;
		}
	}
	*///?}

	private static boolean decide() {
		Minecraft mc = Minecraft.getInstance();
		if (!Streamproof.on()) {
			shutdown();
			return false;
		}
		if (overlay == null) {
			if (Util.getPlatform() != Util.OS.WINDOWS) {
				refuse("Streamproof only works on Windows");
				return false;
			}
			try {
				overlay = OverlayWindow.create(nz.temple.client.compat.Platform.hwnd(mc.getWindow()));
			} catch (RuntimeException | LinkageError e) {
				LOGGER.error("Streamproof could not start", e);
				refuse("Streamproof " + (e.getMessage() == null ? "could not start" : e.getMessage()));
				return false;
			}
		}
		nz.temple.client.mixin.WindowFullscreenAccessor fullscreen = (nz.temple.client.mixin.WindowFullscreenAccessor) (Object) mc.getWindow();
		if (BORDERLESS && mc.options.fullscreen().get() && fullscreen.templenz$exclusiveFullscreen() && !triedBorderless) {
			triedBorderless = true;
			mc.execute(() -> {
				try {
					//? if >=26.3 {
					/*mc.getWindow().setExclusiveFullscreen(false);
					*///?} else {
					fullscreen.templenz$setExclusiveFullscreen(false);
					mc.getWindow().toggleFullScreen();
					mc.getWindow().toggleFullScreen();
					//?}
					notify("Streamproof went borderless", "Exclusive fullscreen hides the overlay you see your visuals in, so the "
							+ "game switched to borderless fullscreen.", false);
				} catch (RuntimeException e) {
					LOGGER.warn("Could not switch to borderless fullscreen", e);
				}
			});
		}
		overlayBlocked = mc.options.fullscreen().get() && fullscreen.templenz$exclusiveFullscreen();
		if (overlayBlocked) {
			if (overlayShown) {
				overlay.hide();
				overlayShown = false;
			}
			if (!warnedFullscreen) {
				warnedFullscreen = true;
				notify("Streamproof needs borderless", (BORDERLESS ? "Turn off Exclusive Fullscreen in Video Settings"
						: "Play in a window (F11)") + " to see your visuals again. Recorders still see plain Minecraft.", false);
			}
		} else {
			warnedFullscreen = false;
			try {
				overlay.follow();
			} catch (RuntimeException e) {
				fail("could not place the overlay", e);
				return false;
			}
			overlayShown = true;
		}
		return true;
	}

	private static RenderTarget mainTarget(GameRenderer renderer) {
		//? if >=26 {
		return renderer.mainRenderTarget();
		//?} else {
		/*return Minecraft.getInstance().getMainRenderTarget();
		*///?}
	}

	private static void setMainTarget(GameRendererTargetAccessor accessor, RenderTarget target) {
		//? if >=26 {
		accessor.templenz$setMainTarget(target);
		//?} else {
		/*((nz.temple.client.mixin.LegacyMinecraftTargetAccessor) Minecraft.getInstance()).templenz$setMainTarget(target);
		*///?}
	}

	public static void beforeLevel(GameRenderer renderer) {
		if (!frame) {
			return;
		}
		RenderTarget main = mainTarget(renderer);
		ensureClean(main);
		copyColor(main, clean);
		Gpu.clearDepthFar(RenderSystem.getDevice().createCommandEncoder(), clean.getDepthTexture());
		worldCaptured = true;
		recording = true;
	}

	public static void afterLevel() {
		recording = false;
	}

	public static void beforeGui(GameRenderer renderer) {
		recording = false;
		if (!frame || worldCaptured) {
			return;
		}
		RenderTarget main = mainTarget(renderer);
		ensureClean(main);
		copyColor(main, clean);
	}

	public static void afterGui(GameRenderer renderer) {
		if (!frame || clean == null) {
			return;
		}
		RenderTarget main = mainTarget(renderer);
		if (overlayShown) {
			GpuTexture frame = toBgra(main);
			readBack(frame != null ? frame : main.getColorTexture(), frame != null);
		}
		GameRendererTargetAccessor accessor = (GameRendererTargetAccessor) renderer;
		if (cleanGui == null) {
			Minecraft mc = Minecraft.getInstance();
			//? if >=26 {
			cleanGui = new GuiRenderer(cleanState, accessor.templenz$features(), List.of(
					new GuiEntityRenderer(mc.getEntityRenderDispatcher()),
					new GuiSkinRenderer(),
					new GuiBookModelRenderer(),
					new GuiBannerResultRenderer(mc.getAtlasManager()),
					new GuiProfilerChartRenderer()));
			cleanGui.registerPanoramaTextures(mc.getTextureManager());
			//?} else {
			/*
			var buffers = accessor.templenz$renderBuffers().bufferSource();
			cleanGui = new GuiRenderer(cleanState, buffers, accessor.templenz$submitNodes(), accessor.templenz$features(), List.of(
					new GuiEntityRenderer(buffers, mc.getEntityRenderDispatcher()),
					new GuiSkinRenderer(buffers),
					new GuiBookModelRenderer(buffers),
					new GuiBannerResultRenderer(buffers, mc.getAtlasManager()),
					new net.minecraft.client.gui.render.pip.GuiSignRenderer(buffers, mc.getAtlasManager()),
					new GuiProfilerChartRenderer(buffers)));
			*///?}
		}
		setMainTarget(accessor, clean);
		cleanPass = true;
		try {
			Gpu.clearDepthFar(RenderSystem.getDevice().createCommandEncoder(), clean.getDepthTexture());
			//? if >=26 {
			cleanGui.render();
			cleanGui.endFrame();
			//?} else {
			/*cleanGui.render(accessor.templenz$fog().getBuffer(net.minecraft.client.renderer.fog.FogRenderer.FogMode.NONE));
			cleanGui.incrementFrameNumber();
			*///?}
		} catch (RuntimeException e) {
			fail("could not draw the recording's HUD", e);
		} finally {
			cleanPass = false;
			setMainTarget(accessor, main);
		}
		copyColor(clean, main);
	}

	private static void ensureClean(RenderTarget main) {
		if (clean == null) {
			clean = nz.temple.client.compat.Gpu.textureTarget("Temple streamproof", main.width, main.height, true, GpuFormat.RGBA8_UNORM);
		} else if (clean.width != main.width || clean.height != main.height) {
			clean.resize(main.width, main.height);
		}
	}

	private static void copyColor(RenderTarget from, RenderTarget to) {
		replaying = true;
		try {
			RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(from.getColorTexture(), to.getColorTexture(), 0, 0, 0, 0, 0,
					Math.min(from.width, to.width), Math.min(from.height, to.height));
		} finally {
			replaying = false;
		}
	}

	public record Targets(GpuTexture mainColor, GpuTexture mainDepth, TextureTarget clean) {
		GpuTextureView map(GpuTextureView view) {
			if (view.texture() == mainColor) {
				return clean.getColorTextureView();
			}
			if (view.texture() == mainDepth) {
				return clean.getDepthTextureView();
			}
			return view;
		}

		public GpuTexture map(GpuTexture texture) {
			if (texture == mainColor) {
				return clean.getColorTexture();
			}
			if (texture == mainDepth) {
				return clean.getDepthTexture();
			}
			return texture;
		}

		boolean main(GpuTexture texture) {
			return texture == mainColor || texture == mainDepth;
		}
	}

	private static @Nullable Targets targets() {
		if (!recording || replaying || clean == null) {
			return null;
		}
		RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		return new Targets(main.getColorTexture(), main.getDepthTexture(), clean);
	}

	public static @Nullable PassRecorder onPassCreated(RenderPassDescriptor descriptor) {
		Targets targets = targets();
		if (targets == null) {
			return null;
		}
		var colors = descriptor.colorAttachments();
		boolean main = false;
		if (!colors.isEmpty()) {
			var first = colors.getFirst();
			main = first != null && first.textureView().texture() == targets.mainColor();
		} else if (descriptor.depthAttachment() != null) {
			main = descriptor.depthAttachment().textureView().texture() == targets.mainDepth();
		}
		return main ? new PassRecorder(descriptor) : null;
	}

	public static void onPassClosed(PassRecorder recorder) {
		Targets targets = new Targets(Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTexture(),
				Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTexture(), clean);
		replaying = true;
		try {
			recorder.replay(targets);
		} catch (RuntimeException e) {
			fail("could not draw the recording's world", e);
		} finally {
			replaying = false;
		}
	}

	public static void unrecorded(Runnable work) {
		boolean was = replaying;
		replaying = true;
		try {
			work.run();
		} finally {
			replaying = was;
		}
	}

	public static void mirror(GpuTexture texture, java.util.function.Consumer<Targets> action) {
		Targets targets = targets();
		if (targets == null || !targets.main(texture)) {
			return;
		}
		replaying = true;
		try {
			action.accept(targets);
		} catch (RuntimeException e) {
			fail("could not mirror a clear onto the recording", e);
		} finally {
			replaying = false;
		}
	}

	private static Boolean sodium;
	private static boolean terrainTwice;

	public static boolean redrawsTerrain(RenderTarget output) {
		if (!recording || replaying || terrainTwice || clean == null) {
			return false;
		}
		if (sodium == null) {
			sodium = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium");
		}
		return sodium && output == Minecraft.getInstance().gameRenderer.mainRenderTarget();
	}

	public static void drawTerrainTwice(Runnable draw) {
		GameRenderer renderer = Minecraft.getInstance().gameRenderer;
		RenderTarget main = mainTarget(renderer);
		GameRendererTargetAccessor accessor = (GameRendererTargetAccessor) renderer;
		terrainTwice = true;
		replaying = true;
		try {
			setMainTarget(accessor, clean);
			try {
				draw.run();
			} catch (RuntimeException e) {
				fail("could not draw the recording's terrain", e);
			} finally {
				setMainTarget(accessor, main);
			}
			draw.run();
		} finally {
			replaying = false;
			terrainTwice = false;
		}
	}

	public static CommandEncoder encoder() {
		return RenderSystem.getDevice().createCommandEncoder();
	}

	private static final class Slot {
		GpuBuffer buffer;
		int width;
		int height;
		boolean busy;
	}

	public static List<com.mojang.blaze3d.pipeline.RenderPipeline> pipelines() {
		ensureBgraPipeline();
		return List.of(bgraPipeline);
	}

	private static void ensureBgraPipeline() {
		if (bgraPipeline == null) {
			bgraPipeline = net.minecraft.client.renderer.RenderPipelines.register(RenderPipeline.builder(net.minecraft.client.renderer.RenderPipelines.GLOBALS_SNIPPET)
					.withLocation(net.minecraft.resources.Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "pipeline/streamproof_bgra"))
					.withVertexShader(net.minecraft.resources.Identifier.withDefaultNamespace("core/screenquad"))
					.withFragmentShader(net.minecraft.resources.Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "core/streamproof_bgra"))
					.withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.IN_SAMPLER)
					.withColorTargetState(new com.mojang.blaze3d.pipeline.ColorTargetState(java.util.Optional.empty(), GpuFormat.RGBA8_UNORM,
							com.mojang.blaze3d.pipeline.ColorTargetState.WRITE_ALL))
					.withPrimitiveTopology(com.mojang.blaze3d.PrimitiveTopology.TRIANGLES)
					.build());
		}
	}

	private static @Nullable GpuTexture toBgra(RenderTarget main) {
		if (bgraFailed || !nz.temple.client.render.ShaderSupport.ok(nz.temple.client.render.ShaderSupport.Effect.STREAMPROOF)) {
			return null;
		}
		try {
			ensureBgraPipeline();
			int w = main.width;
			int h = main.height;
			if (bgra == null || bgra.getWidth(0) != w || bgra.getHeight(0) != h) {
				if (bgraView != null) {
					bgraView.close();
					bgra.close();
				}
				bgra = Gpu.createTexture(() -> "Temple streamproof bgra",
						GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_SRC, GpuFormat.RGBA8_UNORM,
						w, h, 1, 1);
				bgraView = RenderSystem.getDevice().createTextureView(bgra);
			}
			try (var pass = Gpu.openPass(RenderSystem.getDevice().createCommandEncoder(), () -> "Temple streamproof bgra", bgraView,
					java.util.Optional.empty())) {
				pass.setPipeline(Gpu.pipeline(bgraPipeline));
				RenderSystem.bindDefaultUniforms(pass);
				pass.bindTexture("InSampler", main.getColorTextureView(),
						RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.NEAREST));
				Gpu.drawFullscreen(pass);
			}
			return bgra;
		} catch (RuntimeException e) {
			bgraFailed = true;
			LOGGER.warn("Streamproof's BGRA pass failed; the overlay's frame is converted in Java instead", e);
			return null;
		}
	}

	private static int dropped;

	private static void readBack(GpuTexture texture, boolean bgra) {
		int w = texture.getWidth(0);
		int h = texture.getHeight(0);
		Slot slot = null;
		for (int i = 0; i < SLOTS; i++) {
			if (slots[i] == null) {
				slots[i] = new Slot();
			}
			if (!slots[i].busy) {
				slot = slots[i];
				break;
			}
		}
		if (slot == null) {
			if (++dropped > 600) {
				dropped = 0;
				refuse("Streamproof turned off: the overlay stopped updating");
			}
			return;
		}
		dropped = 0;
		if (slot.buffer == null || slot.width != w || slot.height != h) {
			if (slot.buffer != null) {
				slot.buffer.close();
			}
			slot.buffer = RenderSystem.getDevice().createBuffer(() -> "Temple streamproof read-back",
					GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long) w * h * 4);
			slot.width = w;
			slot.height = h;
		}
		Slot target = slot;
		target.busy = true;
		RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(texture, target.buffer, 0, () -> {
			try {
				OverlayWindow window = overlay;
				if (window != null && overlayShown && !target.buffer.isClosed()) {
					//? if >=26 {
					try (var view = target.buffer.map(true, false)) {
					//?} else {
					/*try (var view = RenderSystem.getDevice().createCommandEncoder().mapBuffer(target.buffer, true, false)) {
					*///?}
						window.present(view.data(), target.width, target.height, bgra);
						String dump = dumpTo;
						if (dump != null) {
							dumpTo = null;
							dump(view.data(), target.width, target.height, dump, bgra);
						}
					}
				}
			} catch (RuntimeException e) {
				fail("could not show the overlay", e);
			} finally {
				target.busy = false;
			}
		}, 0);
	}

	private static volatile String dumpTo;

	public static void dumpNextFrame(String file) {
		dumpTo = file;
	}

	public static String state() {
		return "frame=" + frame + " overlay=" + (overlay != null) + " shown=" + overlayShown;
	}

	private static void dump(java.nio.ByteBuffer data, int w, int h, String file, boolean bgra) {
		try (var image = new com.mojang.blaze3d.platform.NativeImage(w, h, false)) {
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int v = data.getInt((x + y * w) * 4);
					int abgr = bgra ? (v & 0xFF00) | ((v & 0xFF) << 16) | ((v >>> 16) & 0xFF) : v;
					image.setPixelABGR(x, h - y - 1, abgr | 0xFF000000);
				}
			}
			image.writeToFile(java.nio.file.Path.of(file));
		} catch (java.io.IOException | RuntimeException e) {
			LOGGER.warn("Could not save the overlay frame", e);
		}
	}

	private static void shutdown() {
		if (overlay != null) {
			try {
				overlay.destroy();
			} catch (RuntimeException e) {
				LOGGER.warn("Could not close the Streamproof overlay", e);
			}
			overlay = null;
		}
		overlayShown = false;
		warnedFullscreen = false;
		overlayBlocked = false;
		for (int i = 0; i < SLOTS; i++) {
			Slot slot = slots[i];
			if (slot != null && !slot.busy && slot.buffer != null) {
				slot.buffer.close();
				slots[i] = null;
			}
		}
	}

	private static void fail(String what, RuntimeException e) {
		LOGGER.error("Streamproof: {}", what, e);
		refuse("Streamproof turned off: " + what);
	}

	private static void refuse(String message) {
		frame = false;
		recording = false;
		Streamproof.turnOff();
		shutdown();
		notify("Streamproof is off", message, true);
	}

	private static void notify(String title, String detail, boolean error) {
		var notifications = TempleNzClient.notifications();
		if (notifications == null) {
			return;
		}
		if (error) {
			notifications.error(title, detail);
		} else {
			notifications.info(title, detail);
		}
	}

	public static net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement hud(
			net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement element) {
		return (graphics, delta) -> {
			if (!cleanPass) {
				graphics.nextStratum();
				element.extractRenderState(graphics, delta);
			}
		};
	}

	public static net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement hud(String name,
			net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement element) {
		return hud(name, () -> true, element);
	}

	public static net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement hud(String name, java.util.function.BooleanSupplier wants,
			net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement element) {
		nz.temple.util.Perf.Section timer = nz.temple.util.Perf.section("hud:" + name);
		return (graphics, delta) -> {
			if (!cleanPass && wants.getAsBoolean()) {
				long began = timer.begin();
				graphics.nextStratum();
				element.extractRenderState(graphics, delta);
				timer.end(began);
			}
		};
	}
}
