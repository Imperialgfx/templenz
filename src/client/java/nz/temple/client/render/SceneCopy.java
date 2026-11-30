package nz.temple.client.render;

import nz.temple.client.compat.Gpu;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import nz.temple.TempleNz;

public final class SceneCopy {
	private static final Logger LOGGER = LoggerFactory.getLogger(TempleNz.NAME + "/scene");
	private static GpuTexture texture;
	private static GpuTextureView view;
	private static boolean latestInCopy;

	@FunctionalInterface
	public interface Pass {
		void draw(GpuTextureView in, GpuTextureView out);
	}

	private SceneCopy() {
	}

	public static void register() {
		LevelRenderEvents.END_MAIN.register(context -> Gpu.outsidePass(() -> resolve(Minecraft.getInstance().gameRenderer.mainRenderTarget())));
	}

	public static GpuTextureView snapshot(RenderTarget main) {
		resolve(main);
		ensure(main);
		RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(main.getColorTexture(), texture, 0, 0, 0, 0, 0,
				main.width, main.height);
		return view;
	}

	public static GpuTextureView view(RenderTarget main) {
		ensure(main);
		return view;
	}

	public static void fullscreen(RenderTarget main, Pass pass) {
		ensure(main);
		if (latestInCopy) {
			pass.draw(view, main.getColorTextureView());
			latestInCopy = false;
		} else {
			pass.draw(main.getColorTextureView(), view);
			latestInCopy = true;
		}
	}

	public static void resolve(RenderTarget main) {
		if (!latestInCopy) {
			return;
		}
		latestInCopy = false;
		if (texture == null || texture.getWidth(0) != main.width || texture.getHeight(0) != main.height) {
			return;
		}
		try {
			nz.temple.client.render.streamproof.StreamproofRenderer.unrecorded(() -> RenderSystem.getDevice().createCommandEncoder()
					.copyTextureToTexture(texture, main.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height));
		} catch (RuntimeException e) {
			LOGGER.error("Could not put the frame back after a full-screen pass", e);
		}
	}

	private static void ensure(RenderTarget main) {
		if (texture != null && texture.getWidth(0) == main.width && texture.getHeight(0) == main.height) {
			return;
		}
		if (view != null) {
			view.close();
		}
		if (texture != null) {
			texture.close();
		}
		latestInCopy = false;
		int usage = GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_RENDER_ATTACHMENT;
		texture = Gpu.createTexture(() -> "Temple.nz scene copy", usage, Gpu.format(main.getColorTexture()), main.width, main.height, 1, 1);
		view = RenderSystem.getDevice().createTextureView(texture);
	}

	public static String selfTest() {
		try {
			snapshot(Minecraft.getInstance().gameRenderer.mainRenderTarget());
			return null;
		} catch (RuntimeException e) {
			return "scene copy: " + e;
		}
	}
}
