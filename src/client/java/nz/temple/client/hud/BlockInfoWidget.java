package nz.temple.client.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;
import nz.temple.anim.Spring;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static nz.temple.client.hud.HudParts.fade;

final class BlockInfoWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private final HudModule settings;
	private Function<Boolean, BlockInfo> blockSource = placeholder -> null;
	private final Spring blockAppear = new Spring(0, 220, 18);
	private final Spring blockX = new Spring(0, 260, 26);
	private final Spring blockY = new Spring(0, 260, 26);
	private final Spring blockW = new Spring(0, 300, 30);
	private boolean blockPlaced;
	private BlockInfo lastBlock;
	private boolean blockFixed;
	private boolean following;
	private float k = 1;

	BlockInfoWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
		this.settings = ctx.settings;
	}

	void setSource(Function<Boolean, BlockInfo> source) {
		blockSource = source;
	}

	@Override
	public String id() {
		return "blockinfo";
	}

	@Override
	public String title() {
		return "Block info";
	}

	@Override
	public void update(HudContext f) {
		k = f.k();
		blockFixed = settings.blockInfoPosition.is("Fixed");
		BlockInfo block = blockSource.apply(HudOverlay.editing() && blockFixed);
		if (block != null) {
			lastBlock = block;
		}
		blockAppear.target = block != null ? 1 : 0;
		following = false;
		if (lastBlock != null) {
			blockW.target = blockWidth(lastBlock, f.dark());
			if (!blockFixed) {
				aimBlock(f.g(), f.delta(), f.dark(), block != null);
				following = true;
			}
		}
	}

	@Override
	public void springs(List<Spring> out) {
		out.add(blockAppear);
		out.add(blockW);
		if (following) {
			out.add(blockX);
			out.add(blockY);
		}
	}

	@Override
	public boolean needsPlayer() {
		return false;
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		int gw = f.gw();
		int gh = f.gh();
		if (lastBlock != null && blockAppear.x > 0.02) {
			if (blockW.x < 1) {
				blockW.snap(blockW.target);
			}
			float bw = blockW.xf();
			float bh = blockHeight(lastBlock);
			float[] pos = blockFixed ? ctx.place("blockinfo", gw / 2f + 24 * k, gh / 2f + 24 * k, bw, bh, gw, gh)
					: new float[] {blockX.xf(), blockY.xf()};
			blockCard(f.g(), lastBlock, Math.max(0, Math.min(1, blockAppear.xf())), pos, bw, bh, f.dark());
		} else if (blockAppear.x <= 0.02) {
			lastBlock = null;
			blockPlaced = false;
		}
	}

	private static final float BLOCK_PAD = 8;
	private static final float BLOCK_ICON = 20;

	private List<String> blockLines(BlockInfo b) {
		List<String> lines = new ArrayList<>(4);
		for (String s : new String[] {b.mining(), b.details()}) {
			if (s != null) {
				lines.add(s);
			}
		}
		return lines;
	}

	private float blockWidth(BlockInfo b, boolean dark) {
		float w = ui.textWidth(b.name(), Fonts.SEMIBOLD, 10.5f);
		if (b.coords() != null) {
			w = Math.max(w, ui.textWidth(b.name(), Fonts.SEMIBOLD, 10.5f) + 8 + ui.textWidth(b.coords(), Fonts.MEDIUM, 8));
		}
		for (String line : blockLines(b)) {
			w = Math.max(w, ui.textWidth(line, Fonts.MEDIUM, 8.5f));
		}
		return (BLOCK_PAD * 2 + BLOCK_ICON + 8 + w) * k;
	}

	private float blockHeight(BlockInfo b) {
		int lines = blockLines(b).size();
		return (BLOCK_PAD * 2 + Math.max(BLOCK_ICON, 13 + lines * 11)) * k;
	}

	private void aimBlock(GuiGraphicsExtractor g, DeltaTracker delta, boolean dark, boolean live) {
		if (ctx.projection() == null || !ctx.projection().ready() || lastBlock == null) {
			return;
		}
		int gw = g.guiWidth();
		int gh = g.guiHeight();
		float w = blockW.target == 0 ? blockWidth(lastBlock, dark) : (float) blockW.target;
		float h = blockHeight(lastBlock);
		Vec3 c = Vec3.atCenterOf(lastBlock.pos());
		float[] s = ctx.projection().toScreen(c.x, c.y, c.z, gw, gh);
		if (s == null) {
			blockAppear.target = 0;
			return;
		}
		float r = Math.max(8, ctx.projection().screenRadius(c.x, c.y, c.z, 0.55, gw, gh));
		boolean left = s[0] > gw * 0.62f;
		float tx = left ? s[0] - r - 10 * k - w : s[0] + r + 10 * k;
		float ty = s[1] - h / 2;
		tx = Math.max(4 * k, Math.min(gw - w - 4 * k, tx));
		ty = Math.max(4 * k, Math.min(gh - h - 4 * k, ty));
		if (!blockPlaced || blockAppear.x < 0.02) {
			blockX.snap(tx);
			blockY.snap(ty);
			blockPlaced = true;
		} else if (live) {
			blockX.target = tx;
			blockY.target = ty;
		}
	}

	private void blockCard(GuiGraphicsExtractor g, BlockInfo b, float a, float[] p, float w, float h, boolean dark) {
		float x = p[0] + (1 - a) * 14 * k;
		float y = p[1];
		float sy = 0.7f + 0.3f * a;
		float cy = y + h / 2;
		float top = cy - h * sy / 2;
		float hh = h * sy;
		ui.alpha(a);
		if (dark) {
			ctx.panel(x, top, w, hh, 7 * k, k);
		} else {
			ui.glass(x, top, w, hh, 12 * k);
		}
		ui.alpha(1);
		if (dark) {
			ctx.gradientLine(k, g, x + 6 * k, top, w - 12 * k, 1.2f * k, 0.2, Math.round(a * 255));
		}
		if (a < 0.35f) {
			return;
		}
		float ta = (a - 0.35f) / 0.65f;
		float pad = BLOCK_PAD * k;
		float icon = BLOCK_ICON * k;
		float ix = x + pad;
		float iy = y + pad;
		ui.fill(ix - 2 * k, iy - 2 * k, icon + 4 * k, icon + 4 * k, 6 * k, fade(Theme.HAIRLINE, ta));
		if (!b.icon().isEmpty()) {
			var pose = g.pose();
			pose.pushMatrix();
			pose.translate(ix + 2 * k, iy + 2 * k);
			pose.scale(icon / 20f, icon / 20f);
			g.item(b.icon(), 0, 0);
			pose.popMatrix();
		}
		float tx = ix + icon + 8 * k;
		float right = x + w - pad;
		ui.textMiddle(b.name(), tx, iy + 5 * k, 10.5f * k, fade(Theme.TEXT, ta), Fonts.SEMIBOLD);
		if (b.coords() != null) {
			float cw = ui.textWidth(b.coords(), Fonts.MEDIUM, 8 * k);
			ui.textMiddle(b.coords(), right - cw, iy + 5.5f * k, 8 * k, fade(Theme.TEXT_PALE, ta), Fonts.MEDIUM);
		}
		float ly = iy + 5 * k + 12 * k;
		for (String line : blockLines(b)) {
			int colour = Theme.TEXT_MUTED;
			if (line == b.mining()) {
				colour = b.miningGood() ? Theme.TEXT : 0xFFFF8A80;
				ui.fill(tx, ly - 2 * k, 4 * k, 4 * k, 2 * k, fade(b.miningGood() ? Theme.GREEN : Theme.RED, ta));
				ui.textMiddle(line, tx + 7 * k, ly, 8.5f * k, fade(colour, ta), Fonts.MEDIUM);
			} else {
				ui.textMiddle(line, tx, ly, 8.5f * k, fade(colour, ta), Fonts.MEDIUM);
			}
			ly += 11 * k;
		}
	}
}
