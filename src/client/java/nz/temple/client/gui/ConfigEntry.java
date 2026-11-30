package nz.temple.client.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public final class ConfigEntry {
	private final String code;
	private String title = "";
	private String description = "";
	private String author = "";
	private int modules;
	private int downloads;
	private int comments;
	private long created;
	private int score;
	private int vote;
	private boolean mine;
	private List<ConfigComment> commentList;
	private String data;

	private ConfigEntry(String code) {
		this.code = code;
	}

	static ConfigEntry fromJson(JsonObject o) {
		ConfigEntry e = new ConfigEntry(string(o, "code"));
		e.title = string(o, "title");
		e.description = string(o, "description");
		e.author = string(o, "author");
		e.modules = (int) number(o, "modules");
		e.downloads = (int) number(o, "downloads");
		e.comments = (int) number(o, "comments");
		e.created = number(o, "created");
		e.score = (int) number(o, "score");
		e.vote = (int) number(o, "vote");
		e.mine = flag(o, "mine");
		e.data = o != null && o.has("data") && !o.get("data").isJsonNull() ? o.get("data").getAsString() : null;
		if (o != null && o.has("comment_list") && o.get("comment_list").isJsonArray()) {
			e.commentList = new ArrayList<>();
			for (JsonElement el : (JsonArray) o.get("comment_list")) {
				e.commentList.add(ConfigComment.fromJson(el.getAsJsonObject()));
			}
		}
		return e;
	}

	public String code() {
		return code;
	}

	public String title() {
		return title;
	}

	public String description() {
		return description;
	}

	public String author() {
		return author;
	}

	public int modules() {
		return modules;
	}

	public int downloads() {
		return downloads;
	}

	public int comments() {
		return comments;
	}

	public long created() {
		return created;
	}

	public int score() {
		return score;
	}

	public int vote() {
		return vote;
	}

	public boolean mine() {
		return mine;
	}

	public List<ConfigComment> commentList() {
		return commentList;
	}

	public String data() {
		return data;
	}

	public boolean hasCode(String other) {
		return code.equals(other);
	}

	public void setVote(int now) {
		score += now - vote;
		vote = now;
	}

	public void setVoteAndScore(int newScore, int newVote) {
		score = newScore;
		vote = newVote;
	}

	public void addComment(ConfigComment comment) {
		List<ConfigComment> fresh = new ArrayList<>();
		fresh.add(comment);
		if (commentList != null) {
			fresh.addAll(commentList);
		}
		commentList = fresh;
		comments++;
	}

	public void removeComment(long id) {
		if (commentList == null) {
			return;
		}
		List<ConfigComment> kept = new ArrayList<>();
		for (ConfigComment c : commentList) {
			if (c.id() != id) {
				kept.add(c);
			}
		}
		commentList = kept;
		comments = Math.max(0, comments - 1);
	}

	static String string(JsonObject o, String key) {
		return o != null && o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
	}

	static long number(JsonObject o, String key) {
		return o != null && o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsLong() : 0;
	}

	static boolean flag(JsonObject o, String key) {
		return o != null && o.has(key) && !o.get(key).isJsonNull() && o.get(key).getAsBoolean();
	}
}
