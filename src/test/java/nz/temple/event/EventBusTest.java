package nz.temple.event;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EventBusTest {
	@Test
	void pausedOwnersResumeWithoutLosingSubscriptions() {
		EventBus bus = new EventBus();
		List<String> got = new ArrayList<>();
		bus.subscribe(new EventBus.Subscription<>("movement", String.class, e -> got.add("move:" + e)));
		bus.subscribe(new EventBus.Subscription<>("camera", String.class, e -> got.add("camera:" + e)));
		bus.post("freecam", owner -> owner.equals("camera"));
		assertEquals(List.of("camera:freecam"), got);
		assertEquals(2, bus.listenerCount(String.class));
		bus.post("normal");
		assertEquals(List.of("camera:freecam", "move:normal", "camera:normal"), got);
	}

	@Test
	void deliversToSubscribersOfTheExactType() {
		EventBus bus = new EventBus();
		List<String> got = new ArrayList<>();
		bus.subscribe(new EventBus.Subscription<>("a", String.class, got::add));
		bus.post("hello");
		bus.post(TickEvent.INSTANCE);
		assertEquals(List.of("hello"), got);
	}

	@Test
	void unsubscribeStopsDelivery() {
		EventBus bus = new EventBus();
		List<String> got = new ArrayList<>();
		EventBus.Subscription<String> sub = new EventBus.Subscription<>("a", String.class, got::add);
		bus.subscribe(sub);
		bus.unsubscribe(sub);
		bus.post("x");
		assertTrue(got.isEmpty());
		assertEquals(0, bus.listenerCount(String.class));
	}

	@Test
	void oneFailingListenerDoesNotStopOthersAndIsReported() {
		EventBus bus = new EventBus();
		List<Object> failedOwners = new ArrayList<>();
		bus.setErrorHandler((owner, error) -> failedOwners.add(owner));
		List<String> got = new ArrayList<>();
		bus.subscribe(new EventBus.Subscription<>("bad", String.class, s -> {
			throw new IllegalStateException("boom");
		}));
		bus.subscribe(new EventBus.Subscription<>("good", String.class, got::add));
		bus.post("x");
		assertEquals(List.of("bad"), failedOwners);
		assertEquals(List.of("x"), got);
	}

	@Test
	void cancellationIsSeenByThePosterAndByLaterListeners() {
		EventBus bus = new EventBus();
		List<String> got = new ArrayList<>();
		bus.subscribe(new EventBus.Subscription<>("blink", PacketSendEvent.class, e -> {
			got.add("blink:" + e.packet());
			e.cancel();
		}));
		bus.subscribe(new EventBus.Subscription<>("log", PacketSendEvent.class, e -> got.add("log:" + e.packet() + ":" + e.isCancelled())));
		PacketSendEvent<String> sent = bus.post(new PacketSendEvent<>("move"));
		assertTrue(sent.isCancelled());
		assertEquals(List.of("blink:move", "log:move:true"), got);
		assertFalse(bus.post(new PacketReceiveEvent<>("chunk")).isCancelled());
	}

	@Test
	void payloadEventsCarryWhatTheyWereGiven() {
		assertEquals(42, new PacketSendEvent<>(42).packet());
		ChunkEvent<Object> chunk = ChunkEvent.unloaded("c");
		assertFalse(chunk.isLoaded());
		assertEquals("c", chunk.chunk());
		assertTrue(ChunkEvent.loaded("c").isLoaded());
		ScreenInitEvent<Object> screen = new ScreenInitEvent<>("title", 800, 600);
		assertEquals("title", screen.screen());
		assertEquals(800, screen.width());
		assertEquals(600, screen.height());
		WorldRenderEvent<Object> render = new WorldRenderEvent<>(WorldRenderEvent.Stage.SUBMITS, 1.5);
		assertEquals(WorldRenderEvent.Stage.SUBMITS, render.stage());
		assertEquals(1.5, render.context());
		HudRenderEvent<Object> hud = new HudRenderEvent<>("frame", 0.25f);
		assertEquals("frame", hud.context());
		assertEquals(0.25f, hud.partialTick());
		List<String> lines = new ArrayList<>(List.of("Diamond"));
		TooltipEvent<String, String> tooltip = new TooltipEvent<>("stack", lines);
		tooltip.lines().add("4 hunger");
		assertEquals("stack", tooltip.stack());
		assertEquals(List.of("Diamond", "4 hunger"), lines);
	}

	@Test
	void chatEventPutsTheSlashBackOnCommands() {
		ChatSendEvent command = new ChatSendEvent("pay bob 5", true);
		assertEquals("/pay bob 5", command.line());
		assertEquals("pay bob 5", command.message());
		assertTrue(command.isCommand());
		ChatSendEvent chat = new ChatSendEvent("hello", false);
		assertEquals("hello", chat.line());
		assertFalse(chat.isCommand());
		assertFalse(chat.isCancelled());
		chat.cancel();
		assertTrue(chat.isCancelled());
	}

	@Test
	void tickPhasesAreSeparateEvents() {
		EventBus bus = new EventBus();
		List<String> got = new ArrayList<>();
		bus.subscribe(new EventBus.Subscription<>("pre", PreTickEvent.class, e -> got.add("pre")));
		bus.subscribe(new EventBus.Subscription<>("post", TickEvent.class, e -> got.add("post")));
		bus.post(PreTickEvent.INSTANCE);
		bus.post(TickEvent.INSTANCE);
		bus.post(PreTickEvent.INSTANCE);
		assertEquals(List.of("pre", "post", "pre"), got);
		bus.subscribe(new EventBus.Subscription<>("world", WorldJoinEvent.class, e -> got.add("join")));
		bus.subscribe(new EventBus.Subscription<>("world", WorldLeaveEvent.class, e -> got.add("leave")));
		bus.post(WorldLeaveEvent.INSTANCE);
		bus.post(WorldJoinEvent.INSTANCE);
		assertEquals(List.of("pre", "post", "pre", "leave", "join"), got);
	}

	@Test
	void hasListenersFollowsSubscriptions() {
		EventBus bus = new EventBus();
		assertFalse(bus.hasListeners(PacketSendEvent.class));
		EventBus.Subscription<PacketSendEvent> sub = new EventBus.Subscription<>("a", PacketSendEvent.class, e -> {
		});
		bus.subscribe(sub);
		assertTrue(bus.hasListeners(PacketSendEvent.class));
		assertFalse(bus.hasListeners(PacketReceiveEvent.class));
		bus.unsubscribe(sub);
		assertFalse(bus.hasListeners(PacketSendEvent.class));
	}

	@Test
	void aFailingListenerDoesNotCancelTheEvent() {
		EventBus bus = new EventBus();
		List<Object> failed = new ArrayList<>();
		bus.setErrorHandler((owner, error) -> failed.add(owner));
		bus.subscribe(new EventBus.Subscription<>("bad", ChatSendEvent.class, e -> {
			throw new IllegalStateException("boom");
		}));
		ChatSendEvent event = bus.post(new ChatSendEvent("hi", false));
		assertFalse(event.isCancelled());
		assertEquals(List.of("bad"), failed);
	}

	@Test
	void listenerMayUnsubscribeItselfWhileEventIsDelivered() {
		EventBus bus = new EventBus();
		List<EventBus.Subscription<String>> holder = new ArrayList<>();
		EventBus.Subscription<String> sub = new EventBus.Subscription<>("self", String.class, s -> bus.unsubscribe(holder.get(0)));
		holder.add(sub);
		bus.subscribe(sub);
		assertDoesNotThrow(() -> bus.post("x"));
		assertEquals(0, bus.listenerCount(String.class));
	}
}
