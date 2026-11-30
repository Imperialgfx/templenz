package nz.temple.social;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class FriendPresence {
	public enum Kind {
		SAME_SERVER,
		ONLINE,
		OFFLINE,
		REQUEST
	}

	public record Alert(Kind kind, String id, String label, String server) {
	}

	public record Request(String id, String discord, String name) {
		public String label() {
			return name != null && !name.isEmpty() ? name + " (" + discord + ")" : discord;
		}
	}

	private Map<String, TempleFriend> friends = new LinkedHashMap<>();
	private Map<String, Request> requests = new LinkedHashMap<>();
	private final Set<UUID> accounts = new HashSet<>();
	private boolean known;

	public synchronized List<Alert> update(List<TempleFriend> now, List<Request> waiting) {
		Map<String, TempleFriend> next = new LinkedHashMap<>();
		for (TempleFriend f : now) {
			next.put(f.id(), f);
			if (f.uuid() != null) {
				accounts.add(f.uuid());
			}
		}
		Map<String, Request> nextRequests = new LinkedHashMap<>();
		for (Request r : waiting) {
			nextRequests.put(r.id(), r);
		}
		List<Alert> out = new ArrayList<>();
		if (known) {
			for (TempleFriend f : next.values()) {
				TempleFriend before = friends.get(f.id());
				boolean wasOnline = before != null && before.online();
				boolean wasHere = before != null && before.sameServer();
				if (f.sameServer() && !wasHere) {
					out.add(new Alert(Kind.SAME_SERVER, f.id(), f.label(), f.server()));
				} else if (f.online() && !wasOnline) {
					out.add(new Alert(Kind.ONLINE, f.id(), f.label(), f.server()));
				} else if (!f.online() && wasOnline) {
					out.add(new Alert(Kind.OFFLINE, f.id(), before.label(), ""));
				}
			}
			for (Request r : nextRequests.values()) {
				if (!requests.containsKey(r.id())) {
					out.add(new Alert(Kind.REQUEST, r.id(), r.label(), ""));
				}
			}
			out.sort((a, b) -> a.kind().compareTo(b.kind()));
		}
		friends = next;
		requests = nextRequests;
		known = true;
		return out;
	}

	public synchronized void leftServer() {
		Map<String, TempleFriend> next = new LinkedHashMap<>();
		for (TempleFriend f : friends.values()) {
			next.put(f.id(), new TempleFriend(f.id(), f.discord(), f.online(), f.uuid(), f.name(), f.server(), false));
		}
		friends = next;
	}

	public synchronized void reset() {
		friends = new LinkedHashMap<>();
		requests = new LinkedHashMap<>();
		accounts.clear();
		known = false;
	}

	public synchronized List<TempleFriend> friends() {
		return List.copyOf(friends.values());
	}

	public synchronized List<Request> requests() {
		return List.copyOf(requests.values());
	}

	public synchronized Set<UUID> accounts() {
		return Set.copyOf(accounts);
	}

	public synchronized String find(String typed, boolean amongRequests) {
		if (typed == null || typed.isBlank()) {
			return null;
		}
		String t = typed.toLowerCase(java.util.Locale.ROOT);
		Map<String, String> names = new HashMap<>();
		if (amongRequests) {
			for (Request r : requests.values()) {
				names.put(r.id(), (r.name() == null ? "" : r.name()) + "\n" + r.discord());
			}
		} else {
			for (TempleFriend f : friends.values()) {
				names.put(f.id(), f.name() + "\n" + f.discord());
			}
		}
		String prefixed = null;
		int prefixes = 0;
		for (Map.Entry<String, String> e : names.entrySet()) {
			for (String n : e.getValue().split("\n")) {
				String low = n.toLowerCase(java.util.Locale.ROOT);
				if (low.isEmpty()) {
					continue;
				}
				if (low.equals(t)) {
					return e.getKey();
				}
				if (low.startsWith(t) && !e.getKey().equals(prefixed)) {
					prefixed = e.getKey();
					prefixes++;
				}
			}
		}
		return prefixes == 1 ? prefixed : null;
	}
}
