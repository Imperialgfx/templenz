package nz.temple.client.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import nz.temple.anim.Spring;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Draw2D;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static nz.temple.client.hud.HudParts.fade;
import static nz.temple.client.hud.HudParts.item;

final class TargetWidget implements HudWidget {
	private static final float CARD_W = Theme.HUD_CARD_W;
	private static final float CARD_H = Theme.HUD_CARD_H;
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private final HudModule settings;
	private final Spring cardAppear = new Spring(0, 200, 16);
	private final Spring cardX = new Spring(0, 240, 24);
	private final Spring cardY = new Spring(0, 240, 24);
	private boolean cardPlaced;
	private Supplier<TargetInfo> targetSource = () -> null;
	private Supplier<LivingEntity> entitySource = () -> null;
	private TargetInfo lastTarget;
	private LivingEntity lastEntity;
	private float shownHealth;
	private float trailHealth;
	private boolean aiming;
	private float cardExtra;
	private float k = 1;

	TargetWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
		this.settings = ctx.settings;
	}

	void setSource(Supplier<TargetInfo> source) {
		targetSource = source;
	}

	void setEntitySource(Supplier<LivingEntity> source) {
		entitySource = source;
	}

	boolean isShowing(LivingEntity entity) {
		return entity == lastEntity && settings.targetHud.get() && settings.targetArmor.get() && cardAppear.x > 0.5;
	}

	@Override
	public String id() {
		return "target";
	}

	@Override
	public String title() {
		return "Target HUD";
	}

	@Override
	public void update(HudContext f) {
		k = f.k();
		TargetInfo target = settings.targetHud.get() ? targetSource.get() : null;
		if (target != null) {
			lastTarget = target;
			lastEntity = entitySource.get();
		}
		cardAppear.target = target != null ? 1 : 0;
		aiming = lastTarget != null && settings.targetPosition.is("Follow target");
		if (aiming) {
			aimCard(f.g(), f.delta(), f.dark());
		}
	}

	@Override
	public void springs(List<Spring> out) {
		out.add(cardAppear);
		if (aiming) {
			out.add(cardX);
			out.add(cardY);
		}
	}

	@Override
	public boolean wanted(HudContext f) {
		return lastTarget != null && cardAppear.x > 0.02;
	}

	@Override
	public boolean needsPlayer() {
		return false;
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		GuiGraphicsExtractor g = f.g();
		int gw = f.gw();
		int gh = f.gh();
		boolean dark = f.dark();
		float elapsed = (float) f.elapsed();
		boolean following = settings.targetPosition.is("Follow target");
		float cw = dark ? 168 * k : CARD_W * k;
		float ch = dark ? (settings.targetArmor.get() ? 44 : 58) * k : CARD_H * k;
		cardExtra = targetPanelHeight(lastEntity, cw);
		float[] pos = following ? new float[] {cardX.xf(), cardY.xf()}
				: ctx.place("target", gw - cw - EDGE * 0.7f * k, gh / 2f - (ch + cardExtra) / 2, cw, ch + cardExtra, gw, gh);
		if (dark) {
			darkCard(g, lastTarget, lastEntity, cardAppear.xf(), elapsed, pos);
		} else {
			glassCard(g, lastTarget, cardAppear.xf(), elapsed, pos);
		}
		float a = cardAppear.xf();
		float panelX = dark ? pos[0] + (1 - a) * 18 * k : pos[0] - (1 - a) * 24 * k;
		targetPanel(g, lastEntity, panelX, pos[1] + ch, cw, a);
	}

	private void aimCard(GuiGraphicsExtractor g, DeltaTracker delta, boolean dark) {
		int gw = g.guiWidth();
		int gh = g.guiHeight();
		float w = dark ? 168 * k : CARD_W * k;
		float h = dark ? 58 * k : CARD_H * k;
		float tx = gw / 2f + 36 * k;
		float ty = gh / 2f - h / 2;
		if (lastEntity != null && ctx.projection() != null && ctx.projection().ready()) {
			float partial = delta.getGameTimeDeltaPartialTick(false);
			Vec3 p = lastEntity.getPosition(partial);
			double cy = p.y + lastEntity.getBbHeight() * 0.6;
			float[] s = ctx.projection().toScreen(p.x, cy, p.z, gw, gh);
			if (s != null) {
				float r = Math.max(10, ctx.projection().screenRadius(p.x, cy, p.z, lastEntity.getBbWidth() * 0.6, gw, gh));
				boolean left = s[0] > gw * 0.62f;
				tx = left ? s[0] - r - 12 * k - w : s[0] + r + 12 * k;
				ty = s[1] - h / 2;
			}
		}
		tx = Math.max(4 * k, Math.min(gw - w - 4 * k, tx));
		ty = Math.max(4 * k, Math.min(gh - h - 4 * k, ty));
		if (!cardPlaced || cardAppear.x < 0.02) {
			cardX.snap(tx);
			cardY.snap(ty);
			cardPlaced = true;
		} else {
			cardX.target = tx;
			cardY.target = ty;
		}
	}

	private long distKey = Long.MIN_VALUE;
	private String distShown = "";
	private long hpKey = Long.MIN_VALUE;
	private String hpShown = "";
	private long absKey = Long.MIN_VALUE;
	private String absShown = "";
	private long metaHp = Long.MIN_VALUE;
	private long metaDist;
	private int metaPing;
	private String metaShown = "";

	private String distanceText(float distance) {
		long key = Math.round(distance * 10);
		if (key != distKey) {
			distKey = key;
			distShown = String.format(Locale.ROOT, "%.1fm", distance);
		}
		return distShown;
	}

	private String healthText(float health) {
		long key = Math.round(health * 10);
		if (key != hpKey) {
			hpKey = key;
			hpShown = String.format(Locale.ROOT, "%.1f", health);
		}
		return hpShown;
	}

	private String absorptionText(float absorption) {
		long key = Math.round(absorption);
		if (key != absKey) {
			absKey = key;
			absShown = String.format(Locale.ROOT, "+%.0f", absorption);
		}
		return absShown;
	}

	private String metaText(float health, float distance, int ping) {
		long hp = Math.round(health * 10);
		long dist = Math.round(distance * 10);
		if (hp != metaHp || dist != metaDist || ping != metaPing) {
			metaHp = hp;
			metaDist = dist;
			metaPing = ping;
			metaShown = String.format(Locale.ROOT, "%.1f hp   %.1f m   %d ms", health, distance, ping);
		}
		return metaShown;
	}

	private void darkCard(GuiGraphicsExtractor g, TargetInfo t, LivingEntity entity, float a, float elapsed, float[] p) {
		float max = Math.max(t.maxHealth(), 1);
		shownHealth += (t.health() - shownHealth) * Math.min(1, elapsed * 12);
		if (trailHealth < shownHealth) {
			trailHealth = shownHealth;
		} else {
			trailHealth += (shownHealth - trailHealth) * Math.min(1, elapsed * 2.2f);
		}
		float w = 168 * k;
		float h = (settings.targetArmor.get() ? 44 : 58) * k;
		float x = p[0] + (1 - a) * 18 * k;
		float y = p[1];
		ui.alpha(a);
		ctx.panel(x, y, w, h + cardExtra, 7 * k, k);
		ui.alpha(1);
		int alpha = Math.round(a * 255);
		ctx.gradientLine(k, g, x + 6 * k, y, w - 12 * k, 1.2f * k, 0.5, alpha);
		float face = 34 * k;
		float fx = x + 8 * k;
		float fy = y + 8 * k;
		if (entity != null && entity.hurtTime > 0) {
			float flash = entity.hurtTime / 10f;
			Draw2D.rect(g, fx - 1, fy - 1, fx + face + 1, fy + face + 1, (Math.round(a * flash * 200) << 24) | 0xFF3B30);
		}
		if (t.skin() != null) {
			var pose = g.pose();
			pose.pushMatrix();
			pose.translate(fx, fy);
			pose.scale(face / 32f, face / 32f);
			PlayerFaceExtractor.extractRenderState(g, t.skin(), 0, 0, 32);
			pose.popMatrix();
		} else {
			ui.fill(fx, fy, face, face, 5 * k, Theme.WELL_ACTIVE);
			if (entity != null) {
				if (a > 0.4f) {
					HudParts.mobHead(g, entity, fx, fy, face);
				}
			} else {
				ui.textMiddle(t.name().substring(0, 1).toUpperCase(Locale.ROOT), fx + face / 2 - 3.5f * k, fy + face / 2, 14 * k, fade(Theme.TEXT, a), Fonts.SEMIBOLD);
			}
		}
		float tx = fx + face + 8 * k;
		float right = x + w - 8 * k;
		ui.text(t.name(), tx, y + 7 * k, 10.5f * k, fade(Theme.TEXT, a), Fonts.SEMIBOLD);
		HudParts.pops(ui, g, entity, tx + ui.textWidth(t.name(), Fonts.SEMIBOLD, 10.5f * k) + 5 * k, y + 7 * k + 6.5f * k, k, a);
		String dist = distanceText(t.distance());
		ui.text(dist, right - ui.textWidth(dist, Fonts.MEDIUM, 9 * k), y + 8 * k, 9 * k, fade(Theme.TEXT_FAINT, a), Fonts.MEDIUM);

		float barY = y + 22 * k;
		float barW = right - tx;
		float barH = 4.5f * k;
		float frac = Math.max(0, Math.min(1, shownHealth / max));
		float trail = Math.max(0, Math.min(1, trailHealth / max));
		Draw2D.rect(g, tx, barY, tx + barW, barY + barH, (Math.round(a * 40) << 24) | Theme.WHITE_RGB);
		Draw2D.rect(g, tx, barY, tx + barW * trail, barY + barH, (Math.round(a * 150) << 24) | Theme.WHITE_RGB);
		int slices = Math.max(1, Math.round(barW * frac / (3 * k)));
		for (int i = 0; i < slices; i++) {
			float s0 = tx + barW * frac * i / slices;
			float s1 = tx + barW * frac * (i + 1) / slices;
			Draw2D.rect(g, s0, barY, s1 + 0.5f, barY + barH, (alpha << 24) | Theme.rgb(Theme.color(i * 0.5 / slices)));
		}
		String hp = healthText(shownHealth);
		ui.text(hp, tx, barY + barH + 3 * k, 9 * k, fade(Theme.TEXT, a), Fonts.SEMIBOLD);
		float cursor = tx + ui.textWidth(hp, Fonts.SEMIBOLD, 9 * k) + 3 * k;
		if (entity != null && entity.getAbsorptionAmount() > 0) {
			String abs = absorptionText(entity.getAbsorptionAmount());
			ui.text(abs, cursor, barY + barH + 3 * k, 9 * k, fade(Theme.YELLOW, a), Fonts.SEMIBOLD);
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			float mine = mc.player.getHealth() + mc.player.getAbsorptionAmount();
			float theirs = t.health() + (entity == null ? 0 : entity.getAbsorptionAmount());
			boolean winning = mine >= theirs;
			String verdict = winning ? "WINNING" : "LOSING";
			ui.text(verdict, right - ui.textWidth(verdict, Fonts.SEMIBOLD, 8.5f * k), barY + barH + 3.5f * k, 8.5f * k,
					fade(winning ? Theme.GREEN : Theme.RED, a), Fonts.SEMIBOLD);
		}
		if (entity != null && !settings.targetArmor.get()) {
			float itemScale = 0.62f * k;
			float ix = tx;
			float iy = y + h - 7 * k - 16 * itemScale;
			ItemStack[] stacks = {entity.getMainHandItem(), entity.getItemBySlot(EquipmentSlot.HEAD), entity.getItemBySlot(EquipmentSlot.CHEST),
					entity.getItemBySlot(EquipmentSlot.LEGS), entity.getItemBySlot(EquipmentSlot.FEET), entity.getItemBySlot(EquipmentSlot.OFFHAND)};
			var pose = g.pose();
			for (ItemStack stack : stacks) {
				if (!stack.isEmpty()) {
					pose.pushMatrix();
					pose.translate(ix, iy);
					pose.scale(itemScale, itemScale);
					g.item(stack, 0, 0);
					g.itemDecorations(mc.font, stack, 0, 0);
					pose.popMatrix();
				}
				ix += 17 * itemScale;
			}
		}
	}

	private void glassCard(GuiGraphicsExtractor g, TargetInfo t, float a, float elapsed, float[] p) {
		float max = Math.max(t.maxHealth(), 1);
		shownHealth += (t.health() - shownHealth) * Math.min(1, elapsed * 10);
		float frac = Math.max(0, Math.min(1, shownHealth / max));
		float sx = (0.8f + 0.2f * a) * k;
		float sy = (0.6f + 0.4f * a) * k;
		ui.transform(p[0] - (1 - a) * 24 * k, p[1] + CARD_H * k / 2 * (1 - sy / k), sx, sy);
		ui.alpha(Math.max(0, Math.min(1, a)));
		ui.glass(0, 0, CARD_W, CARD_H + cardExtra / k, 14);
		ui.fill(0, 0, CARD_W, CARD_H + cardExtra / k, 14, ctx.smoke());
		float face = 34;
		if (t.skin() != null) {
			var pose = g.pose();
			pose.pushMatrix();
			pose.translate(ui.mapX(10), ui.mapY(10));
			pose.scale(sx * face / 32f, sy * face / 32f);
			PlayerFaceExtractor.extractRenderState(g, t.skin(), 0, 0, 32);
			pose.popMatrix();
		} else {
			ui.fill(10, 10, face, face, 9, Theme.WELL_ACTIVE);
			if (lastEntity == null) {
				ui.textMiddle(t.name().substring(0, 1).toUpperCase(Locale.ROOT), 10 + face / 2 - 4, 10 + face / 2, 14, Theme.TEXT, Fonts.SEMIBOLD);
			}
		}
		float tx = 10 + face + 8;
		ui.text(t.name(), tx, 9, 11, Theme.TEXT, Fonts.SEMIBOLD);
		float nameEnd = tx + ui.textWidth(t.name(), Fonts.SEMIBOLD, 11) + 5;
		float popX = ui.mapX(nameEnd);
		float popY = ui.mapY(15.5f);
		float barW = CARD_W - tx - 10;
		ui.fill(tx, 25, barW, 4.5f, 2.25f, 0x5914181E);
		ui.fill(tx, 25, barW * frac, 4.5f, 2.25f, Ui.lerpColor(Theme.RED, Theme.GREEN, frac));
		String meta = metaText(shownHealth, t.distance(), t.ping());
		ui.text(meta, tx, 34, 9.5f, Theme.TEXT_LIGHT, Fonts.MEDIUM);
		float headX = ui.mapX(10);
		float headY = ui.mapY(10);
		float headSize = ui.mapX(10 + face) - headX;
		ui.resetTransform();
		ui.alpha(1);
		if (t.skin() == null && lastEntity != null && a > 0.4f) {
			HudParts.mobHead(g, lastEntity, headX, headY, headSize);
		}
		HudParts.pops(ui, g, lastEntity, popX, popY, sy, a);
	}

	private float targetPanelHeight(LivingEntity entity, float w) {
		if (entity == null) {
			return 0;
		}
		boolean armor = settings.targetArmor.get();
		int effects = settings.targetEffects.get() ? nz.temple.client.util.TargetEffects.of(entity).size() : 0;
		if (!armor && effects == 0) {
			return 0;
		}
		int perRow = Math.max(1, (int) ((w - 12 * k) / (30 * k)));
		int effectRows = effects == 0 ? 0 : (effects + perRow - 1) / perRow;
		return 4 * k + (armor ? 20 * k : 0) + effectRows * 20 * k + 2 * k;
	}

	private void targetPanel(GuiGraphicsExtractor g, LivingEntity entity, float x, float y, float w, float a) {
		if (entity == null || a < 0.02f || cardExtra <= 0) {
			return;
		}
		boolean armor = settings.targetArmor.get();
		List<nz.temple.client.util.TargetEffects.Shown> effects = settings.targetEffects.get()
				? nz.temple.client.util.TargetEffects.of(entity) : List.of();
		if (!armor && effects.isEmpty()) {
			return;
		}
		float slot = 17 * k;
		float rowH = 20 * k;
		int perRow = Math.max(1, (int) ((w - 12 * k) / (30 * k)));
		int effectRows = effects.isEmpty() ? 0 : (effects.size() + perRow - 1) / perRow;
		float px = x;
		ui.fill(px + 9 * k, y, w - 18 * k, Math.max(0.6f, 0.6f * k), 0, fade(Theme.WHITE_24, a));
		float cy = y + 4 * k;
		if (armor) {
			float ix = px + 8 * k;
			for (EquipmentSlot s : HudParts.WORN) {
				if (s == EquipmentSlot.MAINHAND) {
					ix += 5 * k;
				}
				ItemStack stack = entity.getItemBySlot(s);
				boolean totem = stack.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING);
				ui.fill(ix, cy, slot - 2 * k, slot - 2 * k, 4 * k, fade(totem ? Theme.GOLD_SLOT : Theme.HOVER, a));
				if (!stack.isEmpty()) {
					item(g, stack, ix + 1 * k, cy + 0.5f * k, slot - 4 * k);
					HudParts.durability(ui, k, stack, ix, cy, slot, a);
				}
				ix += slot;
			}
			if (entity instanceof net.minecraft.world.entity.player.Player player) {
				String points = String.valueOf(player.getArmorValue());
				float tw = ui.textWidth(points, Fonts.SEMIBOLD, 8.5f * k);
				float rx = px + w - 9 * k - tw;
				Icons.draw(g, Icons.Icon.SHIELD, rx - 6 * k, cy + slot / 2 - 1 * k, 8.5f * k, fade(Theme.BLUE_SOFT, a));
				ui.textMiddle(points, rx, cy + slot / 2 - 1 * k, 8.5f * k, fade(Theme.WHITE_F0, a), Fonts.SEMIBOLD);
			}
			cy += rowH;
		}
		for (int i = 0; i < effects.size(); i++) {
			var e = effects.get(i);
			float ex = px + 8 * k + (i % perRow) * 30 * k;
			float ey = cy + (i / perRow) * rowH;
			boolean harmful = !e.effect().value().isBeneficial();
			ui.fill(ex, ey, 27 * k, slot - 2 * k, 4 * k, fade(harmful ? 0x30FF453A : Theme.WHITE_1C, a));
			var pose = g.pose();
			pose.pushMatrix();
			pose.translate(ex + 1.5f * k, ey + 1 * k);
			float iconScale = (slot - 4 * k) / 18f;
			pose.scale(iconScale, iconScale);
			g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, net.minecraft.client.gui.Hud.getMobEffectSprite(e.effect()),
					0, 0, 18, 18, fade(Theme.TEXT, a));
			pose.popMatrix();
			String label = e.level() > 1 ? HudParts.roman(e.level()) : e.level() == 1 ? "I" : "";
			if (e.ticks() >= 0) {
				int seconds = e.ticks() / 20;
				label = seconds >= 60 ? seconds / 60 + "m" : seconds + "s";
			}
			if (!label.isEmpty()) {
				ui.textMiddle(label, ex + slot - 1 * k, ey + (slot - 2 * k) / 2, 6.5f * k, fade(Theme.TEXT_SOFT, a), Fonts.SEMIBOLD);
			}
		}
	}
}
