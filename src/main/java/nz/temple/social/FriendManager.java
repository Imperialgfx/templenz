package nz.temple.social;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

public final class FriendManager {
	private final Set<String> friends = new LinkedHashSet<>();
	private final java.util.Map<String, Boolean> answers = new java.util.concurrent.ConcurrentHashMap<>();
	private static final int ANSWERS_LIMIT = 1024;
	private Runnable onChange = () -> { };

	public void setOnChange(Runnable onChange) {
		this.onChange = onChange == null ? () -> { } : onChange;
	}

	public void load(java.util.Collection<String> names) {
		friends.clear();
		for (String n : names) {
			friends.add(n.toLowerCase(Locale.ROOT));
		}
		answers.clear();
	}

	public boolean add(String name) {
		boolean changed = friends.add(name.toLowerCase(Locale.ROOT));
		if (changed) {
			answers.clear();
			onChange.run();
		}
		return changed;
	}

	public boolean remove(String name) {
		boolean changed = friends.remove(name.toLowerCase(Locale.ROOT));
		if (changed) {
			answers.clear();
			onChange.run();
		}
		return changed;
	}

	public boolean isFriend(String name) {
		if (name == null || friends.isEmpty()) {
			return false;
		}
		Boolean known = answers.get(name);
		if (known != null) {
			return known;
		}
		boolean friend = friends.contains(name.toLowerCase(Locale.ROOT));
		if (answers.size() >= ANSWERS_LIMIT) {
			answers.clear();
		}
		answers.put(name, friend);
		return friend;
	}

	public Set<String> all() {
		return Set.copyOf(friends);
	}

	public int size() {
		return friends.size();
	}
}
