package nz.temple.client.compat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class XdgFileDialog {
	private XdgFileDialog() {
	}

	static String open(String title, List<String> extensions, String label) {
		String patterns = String.join(" ", extensions.stream().map(e -> "*." + e).toList());
		List<String> zenity = new ArrayList<>(List.of("zenity", "--file-selection", "--title=" + title));
		if (!patterns.isEmpty()) {
			zenity.add("--file-filter=" + (label == null ? patterns : label) + " | " + patterns);
		}
		zenity.add("--file-filter=All files | *");
		String chosen = run(zenity);
		if (chosen != null) {
			return chosen.isEmpty() ? null : chosen;
		}
		String filter = patterns.isEmpty() ? "*" : patterns + "|" + (label == null ? patterns : label);
		chosen = run(List.of("kdialog", "--title", title, "--getopenfilename", System.getProperty("user.home", "."), filter));
		return chosen == null || chosen.isEmpty() ? null : chosen;
	}

	private static String run(List<String> command) {
		try {
			Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
			String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			if (process.waitFor() != 0) {
				return "";
			}
			int newline = out.indexOf('\n');
			return (newline < 0 ? out : out.substring(0, newline)).trim();
		} catch (IOException e) {
			return null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return "";
		}
	}
}
