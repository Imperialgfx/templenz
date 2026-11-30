package nz.temple.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GpuClass {
	private static final Pattern NOUVEAU = Pattern.compile("\\bnv[0-9a-f]{2,3}\\b");
	private static final Pattern NVIDIA_PRO_POTATO = Pattern.compile("\\b(nvs\\s?\\d{3}|k420|k600|p400)\\b");
	private static final Pattern NVIDIA_PRO_LOW = Pattern.compile("\\b(k620|k1200|k2200|p600|p620|t400)\\b");
	private static final Pattern NVIDIA_PRO_MID = Pattern.compile("\\b(p1000|p2000|t600|t1000|t1200)\\b");
	private static final Pattern NVIDIA_GTX_MOBILE = Pattern.compile("\\bgtx\\s?([6-9]\\d\\d)mx?\\b");
	private static final Pattern NVIDIA_MOBILE = Pattern.compile("\\b(?:gt\\s?)?([6-9]\\d\\d)mx?\\b");
	private static final Pattern NVIDIA_OLD = Pattern.compile("\\b(gt\\s?[2-7]\\d\\d|gts\\s?\\d{3}|geforce\\s[1-7]\\d{2}|geforce\\s[89]\\d{3}m?)\\b");
	private static final Pattern NVIDIA_ENTRY = Pattern.compile("\\b(gt\\s?1030|mx\\s?\\d{3}|gtx\\s?[4-7]\\d\\d|gtx\\s?1630)\\b");
	private static final Pattern NVIDIA_MID = Pattern.compile("\\b(gtx\\s?(9\\d\\d|10[5-6]0|16[5-6]0)|rtx\\s?(20|30)50)\\b");
	private static final Pattern AMD_APU_STRONG = Pattern.compile(
			"\\b(6[6-8]0m|7[4-8]0m|8[4-9]0m|80[4-6]0s|rembrandt|phoenix|gfx1035|gfx1103(_r[12])?|gfx115[01])\\b");
	private static final Pattern AMD_OLD = Pattern.compile(
			"\\bradeon\\s?(\\(tm\\))?\\s?(r[2-7]\\b|hd\\s?[4-8]\\d{3})|\\b(kaveri|carrizo|stoney|kabini|mullins|beema|bristol)\\b");
	private static final Pattern AMD_VEGA_IGPU = Pattern.compile("\\bvega\\s?[3-9]\\b|\\bvega\\s(10|11)\\b");
	private static final Pattern AMD_LOW = Pattern.compile(
			"\\b(raven2?|picasso|renoir|cezanne|lucienne|barcelo|dali|pollock|mendocino|vangogh|gfx90[2c]|gfx103[367]|610m|polaris12|rx\\s?5[345]0x?|rx\\s?640)\\b");
	private static final Pattern AMD_MID = Pattern.compile("\\b(rx\\s?(4[6-9]0|5[6-9]0|6[45]00|vega(\\s?(56|64))?)|polaris1[01]|vega10)\\b");
	private static final Pattern INTEL_ARC_DISCRETE = Pattern.compile("\\barc\\b.*\\b[ab]\\d{3}\\b");
	private static final Pattern INTEL_XE = Pattern.compile("\\b(iris|xe)\\b|\\b(tgl|adl|rpl)(-[a-z])?\\s?gt2\\b|\\brpl-[pu]\\b");

	private enum Vendor { NVIDIA, AMD, INTEL, APPLE, OTHER }

	private GpuClass() {
	}

	public static int classify(String name, String kind, int cores, long maxMemoryMb) {
		int level = byCard(name == null ? "" : name.toLowerCase(Locale.ROOT), kind == null ? "" : kind.toUpperCase(Locale.ROOT));
		if (cores > 0 && cores <= 2 || maxMemoryMb > 0 && maxMemoryMb < 1500) {
			level = Math.min(level, QualityGovernor.LOW);
		}
		return level;
	}

	private static int byCard(String n, String kind) {
		if (kind.equals("CPU") || kind.equals("VIRTUAL") || has(n, "llvmpipe", "softpipe", "swiftshader", "software", "basic render",
				"gdi generic", "virgl", "svga", "virtualbox", "parallels", "mali", "adreno", "powervr")) {
			return QualityGovernor.POTATO;
		}
		return switch (vendor(n)) {
			case NVIDIA -> nvidia(n);
			case AMD -> amd(n, kind);
			case INTEL -> intel(n);
			case APPLE -> has(n, "pro", "max", "ultra") ? QualityGovernor.HIGH : QualityGovernor.MEDIUM;
			case OTHER -> kind.equals("INTEGRATED") ? QualityGovernor.LOW : QualityGovernor.HIGH;
		};
	}

	private static Vendor vendor(String n) {
		if (has(n, "nvidia", "geforce", "quadro", "nouveau") || NOUVEAU.matcher(n).find()) {
			return Vendor.NVIDIA;
		}
		if (has(n, "amd", "radeon") || n.matches(".*\\bati\\b.*")) {
			return Vendor.AMD;
		}
		if (n.contains("intel")) {
			return Vendor.INTEL;
		}
		if (n.contains("apple")) {
			return Vendor.APPLE;
		}
		return Vendor.OTHER;
	}

	private static int nvidia(String n) {
		if (n.contains("nouveau") || NOUVEAU.matcher(n).find()) {
			return QualityGovernor.POTATO;
		}
		if (NVIDIA_PRO_POTATO.matcher(n).find()) {
			return QualityGovernor.POTATO;
		}
		if (NVIDIA_PRO_LOW.matcher(n).find()) {
			return QualityGovernor.LOW;
		}
		if (NVIDIA_PRO_MID.matcher(n).find()) {
			return QualityGovernor.MEDIUM;
		}
		Matcher gtxMobile = NVIDIA_GTX_MOBILE.matcher(n);
		if (gtxMobile.find()) {
			int model = Integer.parseInt(gtxMobile.group(1));
			if (model < 670) {
				return QualityGovernor.POTATO;
			}
			return model >= 965 || model >= 870 && model < 900 || model >= 780 && model < 800 ? QualityGovernor.MEDIUM : QualityGovernor.LOW;
		}
		Matcher mobile = NVIDIA_MOBILE.matcher(n);
		if (mobile.find()) {
			int model = Integer.parseInt(mobile.group(1));
			return model >= 930 && model <= 945 ? QualityGovernor.LOW : QualityGovernor.POTATO;
		}
		if (NVIDIA_OLD.matcher(n).find()) {
			return QualityGovernor.POTATO;
		}
		if (NVIDIA_ENTRY.matcher(n).find()) {
			return QualityGovernor.LOW;
		}
		if (NVIDIA_MID.matcher(n).find()) {
			return QualityGovernor.MEDIUM;
		}
		return QualityGovernor.HIGH;
	}

	private static int amd(String n, String kind) {
		if (AMD_APU_STRONG.matcher(n).find()) {
			return QualityGovernor.MEDIUM;
		}
		if (AMD_VEGA_IGPU.matcher(n).find() || AMD_LOW.matcher(n).find()) {
			return QualityGovernor.LOW;
		}
		if (AMD_OLD.matcher(n).find()) {
			return QualityGovernor.POTATO;
		}
		if (n.matches(".*radeon(\\(tm\\))?\\s+graphics.*") || kind.equals("INTEGRATED")) {
			return QualityGovernor.LOW;
		}
		if (AMD_MID.matcher(n).find()) {
			return QualityGovernor.MEDIUM;
		}
		return QualityGovernor.HIGH;
	}

	private static int intel(String n) {
		if (n.contains("arc")) {
			if (INTEL_ARC_DISCRETE.matcher(n).find()) {
				return n.matches(".*\\ba3\\d\\d\\b.*") ? QualityGovernor.MEDIUM : QualityGovernor.HIGH;
			}
			return QualityGovernor.MEDIUM;
		}
		return INTEL_XE.matcher(n).find() ? QualityGovernor.LOW : QualityGovernor.POTATO;
	}

	private static boolean has(String n, String... parts) {
		for (String p : parts) {
			if (n.contains(p)) {
				return true;
			}
		}
		return false;
	}
}
