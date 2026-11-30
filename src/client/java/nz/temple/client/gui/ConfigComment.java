package nz.temple.client.gui;

import com.google.gson.JsonObject;

public record ConfigComment(long id, String author, String text, long created, boolean mine) {
	static ConfigComment fromJson(JsonObject o) {
		return new ConfigComment(ConfigEntry.number(o, "id"), ConfigEntry.string(o, "author"), ConfigEntry.string(o, "text"),
				ConfigEntry.number(o, "created"), ConfigEntry.flag(o, "mine"));
	}
}
