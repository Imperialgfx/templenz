package nz.temple.client.modules.render;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import nz.temple.client.render.WorldEsp;
import nz.temple.client.util.ServerKey;
import nz.temple.event.ChunkEvent;
import nz.temple.event.TickEvent;
import nz.temple.event.WorldLeaveEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ColorSetting;
import nz.temple.setting.NumberSetting;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class LightChanges extends Module {
	private static final long SETTLE_NANOS = 4_000_000_000L;
	private static final long ALERT_GAP_NANOS = 20_000_000_000L;
	private static final int MAX_SECTIONS = 2_000_000;

	private final BoolSetting live;
	private final BoolSetting revisits;
	private final NumberSetting ignoreNear;
	private final BoolSetting chat;
	private final BoolSetting mark;
	private final NumberSetting markTime;
	private final ColorSetting color;

	private final Map<String, Long2LongOpenHashMap> memory = new HashMap<>();
	private final Map<String, LongOpenHashSet> visited = new HashMap<>();
	private final Long2LongOpenHashMap arrived = new Long2LongOpenHashMap();
	private final LongOpenHashSet adopt = new LongOpenHashSet();
	private final Long2LongOpenHashMap lastAlert = new Long2LongOpenHashMap();
	private final List<Revisit> pending = new ArrayList<>();
	private final List<long[]> marks = new ArrayList<>();
	private double lastChatX;
	private double lastChatZ;
	private long lastChatAt;
	private List<WorldEsp.Box> boxes = List.of();
	private int marksVersion;
	private int boxesVersion = -1;
	private int boxesRgb;

	private record Revisit(String where, int cx, int cz, int minSection, long[] before, long arrived) {
	}

	public LightChanges() {
		super("Light Changes", Category.RENDER, "Tells you when block light changes: torches placed or broken, lava, lit furnaces, even out "
				+ "of sight or underground. Also compares chunks you saw earlier when you come back or relog.");
		live = add(new BoolSetting("Live changes", true)
				.describe("Reports blocks starting or stopping to give light in loaded chunks."));
		revisits = add(new BoolSetting("Since last visit", true)
				.describe("When a chunk you saw earlier in this session loads again (coming back or relogging), reports it if its block "
						+ "light is different."));
		ignoreNear = add(new NumberSetting("Ignore near you", 16, 0, 64, 4, " b")
				.describe("Changes this close to you are not reported: mostly your own torches and furnaces."));
		group("Alerts");
		chat = add(new BoolSetting("Chat alerts", true).describe("Writes each change and where it was to chat (only visible to you)."));
		mark = add(new BoolSetting("Mark area", true).describe("Outlines the 16-block area where the light changed."));
		markTime = add(new NumberSetting("Mark time", 60, 5, 600, 5, " s").describe("How long an area stays outlined.")
				.visibleWhen(mark::get));
		color = add(new ColorSetting("Color", 0xFFFFD60A).describe("Outline colour.").visibleWhen(mark::get));
		on(WorldLeaveEvent.class, e -> {
			arrived.clear();
			adopt.clear();
			lastAlert.clear();
			pending.clear();
			marks.clear();
			marksVersion++;
		});
		on(TickEvent.class, e -> settleRevisits());
		on(ChunkEvent.class, e -> {
			if (!e.isLoaded() && e.chunk() instanceof LevelChunk chunk) {
				chunkUnloaded(chunk);
			}
		});
	}

	@Override
	protected void onEnable() {
		seedLoaded();
	}

	@Override
	protected void onDisable() {
		memory.clear();
		visited.clear();
		arrived.clear();
		adopt.clear();
		lastAlert.clear();
		pending.clear();
		marks.clear();
		marksVersion++;
	}

	private static String where() {
		return ServerKey.current() + "|" + ServerKey.dimension();
	}

	private Long2LongOpenHashMap prints(String where) {
		Long2LongOpenHashMap prints = memory.computeIfAbsent(where, k -> new Long2LongOpenHashMap());
		if (prints.size() > MAX_SECTIONS) {
			prints.clear();
			visited.computeIfAbsent(where, k -> new LongOpenHashSet()).clear();
		}
		return prints;
	}

	private void seedLoaded() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			return;
		}
		String where = where();
		LongOpenHashSet seen = visited.computeIfAbsent(where, k -> new LongOpenHashSet());
		int radius = mc.options.getEffectiveRenderDistance() + 1;
		int px = mc.player.blockPosition().getX() >> 4;
		int pz = mc.player.blockPosition().getZ() >> 4;
		long settled = System.nanoTime() - SETTLE_NANOS - 1;
		for (int cx = px - radius; cx <= px + radius; cx++) {
			for (int cz = pz - radius; cz <= pz + radius; cz++) {
				if (mc.level.hasChunk(cx, cz)) {
					long chunk = ChunkPos.pack(cx, cz);
					seen.add(chunk);
					arrived.put(chunk, settled);
					adopt.add(chunk);
				}
			}
		}
	}

	private void chunkUnloaded(LevelChunk chunk) {
		long key = ChunkPos.pack(chunk.getPos().getMinBlockX() >> 4, chunk.getPos().getMinBlockZ() >> 4);
		arrived.remove(key);
	}

	public void blockChanged(BlockPos pos, BlockState before, BlockState after) {
		if (!isEnabled() || before.getLightEmission() == after.getLightEmission()) {
			return;
		}
		long chunk = ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4);
		long now = System.nanoTime();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				adopt.add(ChunkPos.pack((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz));
			}
		}
		if (live.get() && arrived.containsKey(chunk) && now - arrived.get(chunk) > SETTLE_NANOS) {
			int sy = pos.getY() >> 4;
			String what = after.getLightEmission() > before.getLightEmission() ? "Light appeared" : "Light went out";
			alert(pos.getX() >> 4, pos.getZ() >> 4, sy, sy, what, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, now);
		}
	}

	public void ingest(int cx, int cz, BitSet blockMask, BitSet emptyMask, List<byte[]> updates, int minLightSection, int sectionCount,
			boolean liveUpdate) {
		Minecraft mc = Minecraft.getInstance();
		if (!isEnabled() || mc.level == null || mc.player == null || blockMask == null || emptyMask == null || updates == null) {
			return;
		}
		String where = where();
		Long2LongOpenHashMap prints = prints(where);
		LongOpenHashSet seen = visited.computeIfAbsent(where, k -> new LongOpenHashSet());
		long chunk = ChunkPos.pack(cx, cz);
		long now = System.nanoTime();
		boolean known = seen.contains(chunk);
		boolean report = liveUpdate && live.get() && known && arrived.containsKey(chunk) && now - arrived.get(chunk) > SETTLE_NANOS;
		if (!liveUpdate) {
			arrived.put(chunk, now);
			boolean justAdopt = adopt.remove(chunk);
			if (known && revisits.get() && !justAdopt) {
				long[] before = new long[sectionCount];
				for (int i = 0; i < sectionCount; i++) {
					before[i] = prints.get(SectionPos.asLong(cx, minLightSection + i, cz));
				}
				pending.add(new Revisit(where, cx, cz, minLightSection, before, now));
			}
		}
		seen.add(chunk);

		int lowest = Integer.MAX_VALUE;
		int highest = Integer.MIN_VALUE;
		int index = 0;
		for (int i = 0; i < sectionCount; i++) {
			long print;
			if (blockMask.get(i)) {
				byte[] bytes = index < updates.size() ? updates.get(index) : null;
				index++;
				print = bytes == null || bytes.length != 2048 ? 0 : fingerprint(bytes);
			} else if (emptyMask.get(i) || !liveUpdate) {
				print = 0;
			} else {
				continue;
			}
			long section = SectionPos.asLong(cx, minLightSection + i, cz);
			if (prints.get(section) == print) {
				continue;
			}
			if (print == 0) {
				prints.remove(section);
			} else {
				prints.put(section, print);
			}
			lowest = Math.min(lowest, minLightSection + i);
			highest = Math.max(highest, minLightSection + i);
		}
		if (report && lowest <= highest) {
			alert(cx, cz, lowest, highest, "Block light changed", (cx << 4) + 8, ((lowest + highest + 1) << 4) / 2.0, (cz << 4) + 8, now);
		}
	}

	private void settleRevisits() {
		if (pending.isEmpty()) {
			return;
		}
		long now = System.nanoTime();
		String here = where();
		for (Iterator<Revisit> it = pending.iterator(); it.hasNext(); ) {
			Revisit r = it.next();
			if (now - r.arrived() < SETTLE_NANOS) {
				continue;
			}
			it.remove();
			Long2LongOpenHashMap prints = memory.get(r.where());
			if (prints == null || !r.where().equals(here)) {
				continue;
			}
			int lowest = Integer.MAX_VALUE;
			int highest = Integer.MIN_VALUE;
			for (int i = 0; i < r.before().length; i++) {
				if (prints.get(SectionPos.asLong(r.cx(), r.minSection() + i, r.cz())) != r.before()[i]) {
					lowest = Math.min(lowest, r.minSection() + i);
					highest = Math.max(highest, r.minSection() + i);
				}
			}
			if (lowest <= highest) {
				alert(r.cx(), r.cz(), lowest, highest, "Block light changed since you were last here",
						(r.cx() << 4) + 8, ((lowest + highest + 1) << 4) / 2.0, (r.cz() << 4) + 8, now);
			}
		}
	}

	private void alert(int cx, int cz, int lowest, int highest, String what, double x, double y, double z, long now) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		double near = ignoreNear.get();
		if (mc.player.distanceToSqr(x, y, z) < near * near) {
			return;
		}
		long chunk = ChunkPos.pack(cx, cz);
		if (lastAlert.containsKey(chunk) && now - lastAlert.get(chunk) < ALERT_GAP_NANOS) {
			return;
		}
		lastAlert.put(chunk, now);
		if (mark.get()) {
			for (int sy = lowest; sy <= highest; sy++) {
				marks.add(new long[] {SectionPos.asLong(cx, sy, cz), now + (long) (markTime.get() * 1e9)});
			}
			marksVersion++;
		}
		boolean sameSpot = now - lastChatAt < 3_000_000_000L && Math.abs(x - lastChatX) <= 32 && Math.abs(z - lastChatZ) <= 32;
		if (chat.get() && !sameSpot) {
			lastChatX = x;
			lastChatZ = z;
			lastChatAt = now;
			int distance = (int) Math.round(Math.sqrt(mc.player.distanceToSqr(x, y, z)));
			nz.temple.client.compat.Players.message(mc.player, Component.literal("§8[§bTemple§8] §f" + name() + " §7" + what + " at "
					+ nz.temple.client.modules.client.StreamerMode.alert((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z))
					+ " §8(" + distance + " m)"));
		}
	}

	private static long fingerprint(byte[] nibbles) {
		long h = 0xcbf29ce484222325L;
		boolean lit = false;
		for (byte b : nibbles) {
			lit |= b != 0;
			h = (h ^ (b & 0xFF)) * 0x100000001b3L;
		}
		return !lit ? 0 : h == 0 ? 1 : h;
	}

	public void collect(List<WorldEsp.Box> out) {
		if (!isEnabled() || marks.isEmpty()) {
			return;
		}
		long now = System.nanoTime();
		for (Iterator<long[]> it = marks.iterator(); it.hasNext(); ) {
			if (it.next()[1] < now) {
				it.remove();
				marksVersion++;
			}
		}
		int rgb = color.get() & 0xFFFFFF;
		if (boxesVersion != marksVersion || boxesRgb != rgb) {
			boxesVersion = marksVersion;
			boxesRgb = rgb;
			List<WorldEsp.Box> next = new ArrayList<>(marks.size());
			for (long[] m : marks) {
				long s = m[0];
				int x = SectionPos.x(s) << 4, y = SectionPos.y(s) << 4, z = SectionPos.z(s) << 4;
				next.add(new WorldEsp.Box(new AABB(x, y, z, x + 16, y + 16, z + 16), 0xFF000000 | rgb, 0x18000000 | rgb, 0.012f));
			}
			boxes = next;
		}
		out.addAll(boxes);
	}
}
