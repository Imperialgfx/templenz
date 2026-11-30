package nz.temple.client.audio;

import com.mojang.blaze3d.audio.SoundBuffer;
import net.minecraft.resources.Identifier;
import nz.temple.TempleNz;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class CustomHitBuffer {
	public static final Identifier PATH = Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "sounds/hit/custom.ogg");
	private static final long RETIRE_MARGIN_NANOS = 3_000_000_000L;

	private record Retired(SoundBuffer buffer, long deleteAfter) {
	}

	private static Pcm pcm;
	private static double start;
	private static double length;
	private static float gain = 1;
	private static CompletableFuture<SoundBuffer> current;
	private static boolean handedOut;
	private static final List<Retired> RETIRED = new ArrayList<>();
	private static volatile boolean served;

	private CustomHitBuffer() {
	}

	public static synchronized void set(Pcm source, double startSec, double lengthSec, float clipGain) {
		if (source != null && source.samples().length < 2) {
			source = null;
		}
		if (source == pcm && startSec == start && lengthSec == length && clipGain == gain) {
			return;
		}
		if (handedOut) {
			retireCurrent();
		}
		current = null;
		handedOut = false;
		pcm = source;
		start = startSec;
		length = lengthSec;
		gain = clipGain;
		sweep();
	}

	public static synchronized CompletableFuture<SoundBuffer> current() {
		if (current == null && pcm != null) {
			current = CompletableFuture.completedFuture(bake(pcm, start, length, gain));
		}
		handedOut = handedOut || current != null;
		served = served || current != null;
		sweep();
		return current;
	}

	public static boolean served() {
		return served;
	}

	public static synchronized double clipSeconds() {
		return pcm == null ? 0 : length;
	}

	public static synchronized void onLibraryClear() {
		if (current != null) {
			current.join().discardAlBuffer();
			current = null;
		}
		handedOut = false;
		for (Retired r : RETIRED) {
			r.buffer().discardAlBuffer();
		}
		RETIRED.clear();
	}

	private static void retireCurrent() {
		if (current != null) {
			RETIRED.add(new Retired(current.join(), System.nanoTime() + (long) (length * 1e9 * 2) + RETIRE_MARGIN_NANOS));
			current = null;
		}
	}

	private static void sweep() {
		long now = System.nanoTime();
		RETIRED.removeIf(r -> {
			if (now - r.deleteAfter() < 0) {
				return false;
			}
			r.buffer().discardAlBuffer();
			return true;
		});
	}

	private static SoundBuffer bake(Pcm source, double startSec, double lengthSec, float clipGain) {
		float[] s = source.samples();
		int rate = source.rate();
		int from = (int) Math.max(0, Math.min(s.length - 1, Math.round(startSec * rate)));
		int to = (int) Math.max(from + 1, Math.min(s.length, Math.round((startSec + lengthSec) * rate)));
		int n = to - from;
		double fade = Math.max(1, Math.min(220.0 * rate / 44100, n / 4.0));
		ByteBuffer out = ByteBuffer.allocateDirect(n * 2).order(ByteOrder.nativeOrder());
		for (int i = 0; i < n; i++) {
			double env = Math.min(1, Math.min(i / fade + 0.02, (n - i) / fade));
			float v = s[from + i] * clipGain * (float) env;
			v = v / (1 + Math.abs(v) * 0.35f);
			out.putShort((short) Math.round(Math.max(-1, Math.min(1, v)) * 32767));
		}
		out.flip();
		return new SoundBuffer(out, new AudioFormat(rate, 16, 1, true, ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN));
	}
}
