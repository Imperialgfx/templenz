package nz.temple.social;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FriendPresenceTest {
	private static final UUID BOB = UUID.fromString("22222222-2222-2222-2222-222222222222");

	private static TempleFriend offline(String id) {
		return new TempleFriend(id, "bob_dc", false, BOB, "Bob", "2b2t.org", true);
	}

	private static TempleFriend online(String id, boolean here) {
		return new TempleFriend(id, "bob_dc", true, BOB, "Bob", "2b2t.org", here);
	}

	@Test
	void offlineFriendsCarryNoAccountOrServer() {
		TempleFriend f = offline("1");
		assertNull(f.uuid());
		assertEquals("", f.server());
		assertFalse(f.sameServer());
		assertEquals("bob_dc", f.label());
	}

	@Test
	void theFirstUpdateIsQuiet() {
		FriendPresence p = new FriendPresence();
		assertTrue(p.update(List.of(online("1", true)), List.of(new FriendPresence.Request("9", "carl", ""))).isEmpty());
		assertEquals(1, p.friends().size());
		assertEquals(1, p.requests().size());
	}

	@Test
	void announcesOnlineSameServerOfflineAndRequests() {
		FriendPresence p = new FriendPresence();
		p.update(List.of(offline("1")), List.of());
		List<FriendPresence.Alert> a = p.update(List.of(online("1", false)), List.of());
		assertEquals(List.of(new FriendPresence.Alert(FriendPresence.Kind.ONLINE, "1", "Bob", "2b2t.org")), a);
		a = p.update(List.of(online("1", true)), List.of(new FriendPresence.Request("9", "carl", "Carl")));
		assertEquals(FriendPresence.Kind.SAME_SERVER, a.get(0).kind());
		assertEquals(FriendPresence.Kind.REQUEST, a.get(1).kind());
		assertEquals("Carl (carl)", a.get(1).label());
		assertTrue(p.update(List.of(online("1", true)), List.of(new FriendPresence.Request("9", "carl", "Carl"))).isEmpty());
		a = p.update(List.of(offline("1")), List.of());
		assertEquals(List.of(new FriendPresence.Alert(FriendPresence.Kind.OFFLINE, "1", "Bob", "")), a);
	}

	@Test
	void joiningAServerWhereAFriendPlaysSaysSoAgain() {
		FriendPresence p = new FriendPresence();
		p.update(List.of(online("1", true)), List.of());
		p.leftServer();
		List<FriendPresence.Alert> a = p.update(List.of(online("1", true)), List.of());
		assertEquals(FriendPresence.Kind.SAME_SERVER, a.get(0).kind());
	}

	@Test
	void accountsAreRememberedUntilReset() {
		FriendPresence p = new FriendPresence();
		p.update(List.of(online("1", false)), List.of());
		p.update(List.of(offline("1")), List.of());
		assertTrue(p.accounts().contains(BOB));
		p.reset();
		assertTrue(p.accounts().isEmpty());
		assertTrue(p.update(List.of(online("1", false)), List.of()).isEmpty());
	}

	@Test
	void findsByExactNameOrUniquePrefix() {
		FriendPresence p = new FriendPresence();
		p.update(List.of(online("1", false), new TempleFriend("2", "bobby_dc", false, null, "", "", false)),
				List.of(new FriendPresence.Request("9", "carl", "Carl")));
		assertEquals("1", p.find("bob", false));
		assertEquals("1", p.find("BOB_DC", false));
		assertNull(p.find("bo", false));
		assertEquals("2", p.find("bobby", false));
		assertEquals("9", p.find("car", true));
		assertNull(p.find("car", false));
	}
}
