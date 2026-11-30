package nz.temple.module;

import nz.temple.event.EventBus;
import nz.temple.setting.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class ModuleManager {
	private final EventBus bus;
	private final List<Module> modules = new ArrayList<>();
	private final List<Consumer<Module>> toggleListeners = new ArrayList<>();
	private final List<BiConsumer<Module, Throwable>> errorListeners = new ArrayList<>();
	private final Map<Class<?>, Object> byType = new ConcurrentHashMap<>();
	private static final Object NONE = new Object();
	private volatile List<Module> shownList;
	private volatile long shownAt;
	private final Map<Category, List<Module>> byCategory = new ConcurrentHashMap<>();
	private volatile String searchedFor;
	private volatile List<Module> searchHits = List.of();
	private volatile String settingsSearchedFor;
	private volatile List<SettingMatch> settingHits = List.of();
	private volatile long settingHitsAt;
	private Predicate<Module> enableGuard;

	public ModuleManager(EventBus bus) {
		this.bus = bus;
		bus.setErrorHandler((owner, error) -> {
			if (owner instanceof Module module) {
				module.setEnabled(false);
				errorListeners.forEach(l -> l.accept(module, error));
			}
		});
	}

	public EventBus bus() {
		return bus;
	}

	public <M extends Module> M register(M module) {
		if (byName(module.name()) != null) {
			throw new IllegalArgumentException("Duplicate module name: " + module.name());
		}
		modules.add(module);
		module.guardEnable(enableGuard);
		byType.clear();
		byCategory.clear();
		searchedFor = null;
		settingsSearchedFor = null;
		shownList = null;
		module.attach(bus);
		module.addToggleListener(m -> {
			shownList = null;
			toggleListeners.forEach(l -> l.accept(m));
		});
		if (module.visible() != null) {
			module.visible().addListener(() -> shownList = null);
		}
		module.addChangeListener(() -> settingsSearchedFor = null);
		return module;
	}

	public List<Module> all() {
		return Collections.unmodifiableList(modules);
	}

	public void setEnableGuard(Predicate<Module> guard) {
		enableGuard = guard;
		for (Module m : modules) {
			m.guardEnable(guard);
		}
	}

	public Predicate<Module> enableGuard() {
		return enableGuard;
	}

	public Module byName(String name) {
		for (Module m : modules) {
			if (m.name().equalsIgnoreCase(name)) {
				return m;
			}
		}
		return null;
	}

	public <M extends Module> M get(Class<M> type) {
		Object hit = byType.get(type);
		if (hit == null) {
			hit = NONE;
			for (Module m : modules) {
				if (type.isInstance(m)) {
					hit = m;
					break;
				}
			}
			byType.put(type, hit);
		}
		return hit == NONE ? null : type.cast(hit);
	}

	public List<Module> inCategory(Category category) {
		if (category == null) {
			return List.of();
		}
		List<Module> list = byCategory.get(category);
		if (list == null) {
			List<Module> found = new ArrayList<>();
			for (Module m : modules) {
				if (m.category() == category && m.listedInCategory()) {
					found.add(m);
				}
			}
			list = List.copyOf(found);
			byCategory.put(category, list);
		}
		return list;
	}

	private record Ranked(Module module, int at) {
	}

	public List<Module> search(String term) {
		if (term.equals(searchedFor)) {
			return searchHits;
		}
		String t = term.trim().toLowerCase(Locale.ROOT);
		List<Module> hits;
		if (t.isEmpty()) {
			hits = List.of();
		} else {
			List<Ranked> found = new ArrayList<>();
			for (Module m : modules) {
				int at = m.name().toLowerCase(Locale.ROOT).indexOf(t);
				if (at >= 0) {
					found.add(new Ranked(m, at));
				}
			}
			found.sort(Comparator.comparingInt(Ranked::at).thenComparing(r -> r.module().name()));
			hits = found.stream().map(Ranked::module).toList();
		}
		searchHits = hits;
		searchedFor = term;
		return hits;
	}

	public record SettingMatch(Module module, Setting<?> setting) {
	}

	private record RankedMatch(SettingMatch match, int at) {
	}

	public List<SettingMatch> searchSettings(String term) {
		long now = System.nanoTime();
		if (term.equals(settingsSearchedFor) && now - settingHitsAt <= 1_000_000_000L) {
			return settingHits;
		}
		String t = term.trim().toLowerCase(Locale.ROOT);
		List<SettingMatch> hits;
		if (t.isEmpty()) {
			hits = List.of();
		} else {
			List<RankedMatch> found = new ArrayList<>();
			for (Module m : modules) {
				if (m.name().toLowerCase(Locale.ROOT).contains(t)) {
					continue;
				}
				for (Setting<?> s : m.allSettings()) {
					if (!s.isVisible()) {
						continue;
					}
					int at = s.name().toLowerCase(Locale.ROOT).indexOf(t);
					if (at >= 0) {
						found.add(new RankedMatch(new SettingMatch(m, s), at));
					}
				}
			}
			found.sort(Comparator.comparingInt(RankedMatch::at)
					.thenComparing(r -> r.match().setting().name())
					.thenComparing(r -> r.match().module().name()));
			hits = found.stream().map(RankedMatch::match).toList();
		}
		settingHits = hits;
		settingHitsAt = now;
		settingsSearchedFor = term;
		return hits;
	}

	public List<Module> moduleList() {
		List<Module> list = shownList;
		long now = System.nanoTime();
		if (list == null || now - shownAt > 1_000_000_000L) {
			shownAt = now;
			list = modules.stream()
					.filter(m -> m.isEnabled() && !m.isAlwaysOn() && m.visible().get())
					.sorted(Comparator.<Module>comparingInt(m -> m.name().length()).reversed().thenComparing(Module::name))
					.toList();
			shownList = list;
		}
		return list;
	}

	public void addToggleListener(Consumer<Module> listener) {
		toggleListeners.add(listener);
	}

	public void removeToggleListener(Consumer<Module> listener) {
		toggleListeners.remove(listener);
	}

	public void addErrorListener(BiConsumer<Module, Throwable> listener) {
		errorListeners.add(listener);
	}
}
