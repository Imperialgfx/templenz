package nz.temple.util;

import java.util.HashSet;
import java.util.Set;

public final class AttackCycle {
	private Object owner;
	private final Set<Integer> targets = new HashSet<>();

	public boolean allows(Object source, int target) {
		return source != null && (owner == null || owner == source) && !targets.contains(target);
	}

	public void executed(Object source, int target) {
		owner = java.util.Objects.requireNonNull(source);
		targets.add(target);
	}

	public void clear() {
		owner = null;
		targets.clear();
	}
}
