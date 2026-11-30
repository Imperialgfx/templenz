package nz.temple.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import nz.temple.TempleNz;

public final class Fonts {
	public static final float DESIGN_SIZE = 16f;
	public static final FontDescription MEDIUM = new FontDescription.Resource(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "inter_medium"));
	public static final FontDescription SEMIBOLD = new FontDescription.Resource(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "inter_semibold"));
	public static final FontDescription UI_MEDIUM = new FontDescription.Resource(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "inter_ui_medium"));
	public static final FontDescription UI_SEMIBOLD = new FontDescription.Resource(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "inter_ui_semibold"));

	private static final int[] RASTERS = {16, 20, 24, 28, 32, 40, 48, 56, 64, 80, 96};
	private static final FontDescription[] MEDIUM_CUTS = cuts("inter_medium", MEDIUM);
	private static final FontDescription[] SEMIBOLD_CUTS = cuts("inter_semibold", SEMIBOLD);

	private Fonts() {
	}

	private static final java.util.Set<Object> SMOOTH = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

	private static volatile java.lang.ref.WeakReference<?>[] smoothRefs = new java.lang.ref.WeakReference<?>[0];

	private static volatile Object lastSmooth;
	private static volatile Plain lastPlain;

	private record Plain(Object atlas, java.lang.ref.WeakReference<?>[] checkedAgainst) {
	}

	public static void smooth(Object atlasView) {
		synchronized (SMOOTH) {
			SMOOTH.add(atlasView);
			java.lang.ref.WeakReference<?>[] refs = new java.lang.ref.WeakReference<?>[SMOOTH.size()];
			int n = 0;
			for (Object atlas : SMOOTH) {
				refs[n++] = new java.lang.ref.WeakReference<>(atlas);
			}
			smoothRefs = n == refs.length ? refs : java.util.Arrays.copyOf(refs, n);
		}
		RENDER_CACHE.clear();
	}

	public static boolean isSmooth(Object atlasView) {
		if (atlasView == null) {
			return false;
		}
		if (atlasView == lastSmooth) {
			return true;
		}
		java.lang.ref.WeakReference<?>[] refs = smoothRefs;
		Plain plain = lastPlain;
		if (plain != null && plain.atlas == atlasView && plain.checkedAgainst == refs) {
			return false;
		}
		for (java.lang.ref.WeakReference<?> ref : refs) {
			if (ref.get() == atlasView) {
				lastSmooth = atlasView;
				return true;
			}
		}
		lastPlain = new Plain(atlasView, refs);
		return false;
	}

	private record Measured(Component text, String shown, int width) {
	}

	private static final class Key {
		String s;
		FontDescription font;

		Key(String s, FontDescription font) {
			this.s = s;
			this.font = font;
		}

		@Override
		public boolean equals(Object o) {
			return o instanceof Key k && k.font.equals(font) && k.s.equals(s);
		}

		@Override
		public int hashCode() {
			return s.hashCode() * 31 + font.hashCode();
		}
	}

	private static final Key LOOKUP = new Key("", MEDIUM);
	private static final int CACHE_LIMIT = 2048;
	private static final java.util.Map<Key, Measured> RENDER_CACHE = new java.util.LinkedHashMap<>(CACHE_LIMIT * 4 / 3, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(java.util.Map.Entry<Key, Measured> eldest) {
			return size() > CACHE_LIMIT;
		}
	};

	private static Measured measured(String s, FontDescription font) {
		String shown = nz.temple.client.modules.render.Spoof.apply(s);
		Key key = LOOKUP;
		key.s = s;
		key.font = font;
		Measured m = RENDER_CACHE.get(key);
		if (m != null && m.shown.equals(shown)) {
			return m;
		}
		Component text = Component.literal(s).withStyle(Style.EMPTY.withFont(font));
		m = new Measured(text, shown, Minecraft.getInstance().font.width(text));
		RENDER_CACHE.put(new Key(s, font), m);
		return m;
	}

	private static boolean cacheable() {
		return com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread();
	}

	private static FontDescription[] cuts(String name, FontDescription base) {
		FontDescription[] out = new FontDescription[RASTERS.length];
		for (int i = 0; i < RASTERS.length; i++) {
			out[i] = RASTERS[i] == 48 ? base
					: new FontDescription.Resource(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, name + "_" + RASTERS[i]));
		}
		return out;
	}

	public static FontDescription sized(FontDescription font, float pixels) {
		FontDescription[] cuts = font == MEDIUM ? MEDIUM_CUTS : font == SEMIBOLD ? SEMIBOLD_CUTS : null;
		if (cuts == null) {
			return font;
		}
		for (int i = 0; i < RASTERS.length; i++) {
			if (RASTERS[i] >= pixels - 0.5f) {
				return cuts[i];
			}
		}
		return cuts[cuts.length - 1];
	}

	public static Component text(String s, FontDescription font) {
		if (s != null && cacheable()) {
			return measured(s, font).text;
		}
		return Component.literal(s).withStyle(Style.EMPTY.withFont(font));
	}

	public static Component widget(Component label, boolean bold) {
		if (label == null || !nz.temple.client.modules.client.MenuModule.themedSettings()) {
			return label;
		}
		if (!FontDescription.DEFAULT.equals(label.getStyle().getFont())) {
			return label;
		}
		FontDescription font = bold ? UI_SEMIBOLD : UI_MEDIUM;
		return label.copy().withStyle(style -> style.withFont(font));
	}

	public static float width(String s, FontDescription font, float size) {
		if (s != null && cacheable()) {
			return measured(s, font).width * size / DESIGN_SIZE;
		}
		return Minecraft.getInstance().font.width(text(s, font)) * size / DESIGN_SIZE;
	}
}
