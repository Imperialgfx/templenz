package nz.temple.module;

import org.junit.jupiter.api.Test;
import nz.temple.event.ChatSendEvent;
import nz.temple.event.EventBus;
import nz.temple.event.PacketSendEvent;
import nz.temple.event.PreTickEvent;
import nz.temple.event.TickEvent;
import nz.temple.event.WorldLeaveEvent;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.NumberSetting;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ModuleTest {
	static final class Sample extends Module {
		final AtomicInteger ticks = new AtomicInteger();
		final NumberSetting range = add(new NumberSetting("Range", 4.5, 3, 6, 0.1, " m"));
		final BoolSetting rotate;

		Sample() {
			super("Sample", Category.COMBAT, "Test module");
			group();
			rotate = add(new BoolSetting("Rotate", true));
			on(TickEvent.class, e -> ticks.incrementAndGet());
		}
	}

	static final class Always extends Module {
		Always() {
			super("Always", Category.CLIENT, "Always on", true);
		}
	}

	static final class Listener extends Module {
		final java.util.List<String> got = new java.util.ArrayList<>();
		int preTicks;
		boolean dropMovement;

		Listener() {
			super("Listener", Category.COMBAT, "Test module");
			on(PreTickEvent.class, e -> preTicks++);
			on(TickEvent.class, e -> got.add("tick"));
			on(PacketSendEvent.class, e -> {
				got.add("send:" + e.packet());
				if (dropMovement && "move".equals(e.packet())) {
					e.cancel();
				}
			});
			on(ChatSendEvent.class, e -> {
				if (e.line().contains("123")) {
					e.cancel();
				}
			});
			on(WorldLeaveEvent.class, e -> {
				got.add("leave");
				preTicks = 0;
			});
		}
	}

	@Test
	void listensOnlyWhileEnabled() {
		EventBus bus = new EventBus();
		Sample m = new Sample();
		m.attach(bus);
		bus.post(TickEvent.INSTANCE);
		assertEquals(0, m.ticks.get());
		m.setEnabled(true);
		bus.post(TickEvent.INSTANCE);
		m.toggle();
		bus.post(TickEvent.INSTANCE);
		assertEquals(1, m.ticks.get());
		assertEquals(0, bus.listenerCount(TickEvent.class));
	}

	@Test
	void everyDeclaredHandlerIsSubscribedOnlyWhileEnabled() {
		EventBus bus = new EventBus();
		Listener m = new Listener();
		m.attach(bus);
		assertFalse(bus.hasListeners(PreTickEvent.class));
		assertFalse(bus.hasListeners(PacketSendEvent.class));
		assertFalse(bus.hasListeners(WorldLeaveEvent.class));
		bus.post(PreTickEvent.INSTANCE);
		bus.post(new PacketSendEvent<>("move"));
		bus.post(WorldLeaveEvent.INSTANCE);
		assertEquals(0, m.preTicks);
		assertTrue(m.got.isEmpty());

		m.setEnabled(true);
		assertEquals(1, bus.listenerCount(PreTickEvent.class));
		assertEquals(1, bus.listenerCount(TickEvent.class));
		assertEquals(1, bus.listenerCount(PacketSendEvent.class));
		assertEquals(1, bus.listenerCount(ChatSendEvent.class));
		assertEquals(1, bus.listenerCount(WorldLeaveEvent.class));
		bus.post(PreTickEvent.INSTANCE);
		bus.post(TickEvent.INSTANCE);
		bus.post(new PacketSendEvent<>("move"));
		bus.post(WorldLeaveEvent.INSTANCE);
		assertEquals(java.util.List.of("tick", "send:move", "leave"), m.got);
		assertEquals(0, m.preTicks);

		m.setEnabled(false);
		assertFalse(bus.hasListeners(PreTickEvent.class));
		assertFalse(bus.hasListeners(TickEvent.class));
		assertFalse(bus.hasListeners(PacketSendEvent.class));
		assertFalse(bus.hasListeners(ChatSendEvent.class));
		assertFalse(bus.hasListeners(WorldLeaveEvent.class));
		bus.post(PreTickEvent.INSTANCE);
		bus.post(new PacketSendEvent<>("move"));
		assertEquals(0, m.preTicks);
		assertEquals(3, m.got.size());
	}

	@Test
	void aModuleCancelsOnlyWhileEnabled() {
		EventBus bus = new EventBus();
		Listener m = new Listener();
		m.attach(bus);
		m.dropMovement = true;
		assertFalse(bus.post(new PacketSendEvent<>("move")).isCancelled());
		m.setEnabled(true);
		assertTrue(bus.post(new PacketSendEvent<>("move")).isCancelled());
		assertFalse(bus.post(new PacketSendEvent<>("chat")).isCancelled());
		assertTrue(bus.post(new ChatSendEvent("I am at 123 64 -400", false)).isCancelled());
		assertFalse(bus.post(new ChatSendEvent("hello", false)).isCancelled());
		m.toggle();
		assertFalse(bus.post(new PacketSendEvent<>("move")).isCancelled());
		assertFalse(bus.post(new ChatSendEvent("I am at 123 64 -400", false)).isCancelled());
	}

	@Test
	void handlersAreSubscribedWhenAttachedAlreadyEnabled() {
		EventBus bus = new EventBus();
		Listener m = new Listener();
		m.setEnabled(true);
		assertFalse(bus.hasListeners(PreTickEvent.class));
		m.attach(bus);
		assertTrue(bus.hasListeners(PreTickEvent.class));
		bus.post(PreTickEvent.INSTANCE);
		assertEquals(1, m.preTicks);
	}

	@Test
	void settingsAreGroupedInOrder() {
		Sample m = new Sample();
		assertEquals(2, m.groups().size());
		assertSame(m.range, m.groups().get(0).get(0));
		assertSame(m.rotate, m.groups().get(1).get(0));
		assertSame(m.rotate, m.setting("rotate"));
	}

	@Test
	void changeAndToggleListenersFire() {
		Sample m = new Sample();
		AtomicInteger changes = new AtomicInteger();
		AtomicInteger toggles = new AtomicInteger();
		m.addChangeListener(changes::incrementAndGet);
		m.addToggleListener(mod -> toggles.incrementAndGet());
		m.range.set(5.0);
		m.keybind().set(82);
		m.disableOnKeyRelease().set(true);
		m.setEnabled(true);
		assertEquals(4, changes.get());
		assertEquals(1, toggles.get());
	}

	@Test
	void alwaysOnModulesCannotBeDisabled() {
		Always m = new Always();
		m.setEnabled(false);
		assertTrue(m.isEnabled());
	}
}
