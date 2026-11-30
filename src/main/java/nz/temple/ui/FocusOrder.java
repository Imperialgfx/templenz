package nz.temple.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public final class FocusOrder<T> {
	private Object[] ids = new Object[64];
	private int[] groups = new int[64];
	private int count;
	private boolean inOrder = true;
	private int[] order;
	private T focused;
	private boolean visible;
	private T reveal;
	private T pendingReveal;

	public void begin() {
		Arrays.fill(ids, 0, count, null);
		count = 0;
		inOrder = true;
		order = null;
		reveal = pendingReveal;
		pendingReveal = null;
	}

	public void add(T id, int group) {
		if (count == ids.length) {
			ids = Arrays.copyOf(ids, count * 2);
			groups = Arrays.copyOf(groups, count * 2);
		}
		if (count > 0 && group < groups[count - 1]) {
			inOrder = false;
		}
		ids[count] = id;
		groups[count] = group;
		count++;
		order = null;
	}

	private int[] order() {
		if (order == null) {
			int[] o = new int[count];
			for (int i = 0; i < count; i++) {
				o[i] = i;
			}
			if (!inOrder) {
				Integer[] boxed = new Integer[count];
				for (int i = 0; i < count; i++) {
					boxed[i] = i;
				}
				Arrays.sort(boxed, (a, b) -> Integer.compare(groups[a], groups[b]));
				for (int i = 0; i < count; i++) {
					o[i] = boxed[i];
				}
			}
			order = o;
		}
		return order;
	}

	@SuppressWarnings("unchecked")
	private T id(int position) {
		return (T) ids[order()[position]];
	}

	private int group(int position) {
		return groups[order()[position]];
	}

	public T focused() {
		return focused;
	}

	public boolean visible() {
		return visible;
	}

	public boolean isFocused(T id) {
		return visible && focused != null && Objects.equals(focused, id);
	}

	public void hide() {
		visible = false;
	}

	public void focus(T id) {
		focused = id;
		visible = id != null;
		pendingReveal = id;
	}

	public T reveal() {
		return reveal;
	}

	public int count() {
		return count;
	}

	public int focusedGroup() {
		int at = positionOfFocused();
		return at < 0 ? Integer.MIN_VALUE : group(at);
	}

	private int positionOfFocused() {
		for (int i = 0; i < count; i++) {
			if (Objects.equals(id(i), focused)) {
				return i;
			}
		}
		return -1;
	}

	public boolean step(int delta) {
		if (count == 0) {
			return false;
		}
		int at = positionOfFocused();
		int to = at < 0 ? (delta > 0 ? 0 : count - 1) : Math.floorMod(at + delta, count);
		focus(id(to));
		return true;
	}

	public boolean stepInGroup(int delta) {
		int at = positionOfFocused();
		if (at < 0) {
			return step(delta);
		}
		int to = at + delta;
		focus(to < 0 || to >= count || group(to) != group(at) ? id(at) : id(to));
		return true;
	}

	public boolean edge(boolean last) {
		int at = positionOfFocused();
		if (at < 0) {
			return step(last ? -1 : 1);
		}
		int step = last ? 1 : -1;
		int to = at;
		while (to + step >= 0 && to + step < count && group(to + step) == group(at)) {
			to += step;
		}
		focus(id(to));
		return true;
	}

	public boolean stepGroup(int delta) {
		int at = positionOfFocused();
		if (at < 0) {
			return step(delta);
		}
		List<Integer> present = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			if (present.isEmpty() || present.get(present.size() - 1) != group(i)) {
				present.add(group(i));
			}
		}
		int group = group(at);
		int target = present.get(Math.floorMod(present.indexOf(group) + delta, present.size()));
		int position = 0;
		for (int i = at - 1; i >= 0 && group(i) == group; i--) {
			position++;
		}
		int first = -1;
		int size = 0;
		for (int i = 0; i < count; i++) {
			if (group(i) == target) {
				if (first < 0) {
					first = i;
				}
				size++;
			}
		}
		focus(id(first + Math.min(position, size - 1)));
		return true;
	}
}
