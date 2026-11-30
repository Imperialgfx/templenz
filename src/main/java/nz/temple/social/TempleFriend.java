package nz.temple.social;

import java.util.UUID;

public record TempleFriend(String id, String discord, boolean online, UUID uuid, String name, String server, boolean sameServer) {
	public TempleFriend {
		discord = discord == null ? "" : discord;
		name = name == null ? "" : name;
		server = server == null ? "" : server;
		if (!online) {
			uuid = null;
			name = "";
			server = "";
			sameServer = false;
		}
	}

	public String label() {
		return !name.isEmpty() ? name : !discord.isEmpty() ? discord : "A friend";
	}
}
