package nz.temple.util;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TargetRulesTest {
	private static final String PLAYER = "minecraft:player";
	private static final String ZOMBIE = "minecraft:zombie";

	private static TargetRules.Candidate player(boolean untouchable, boolean invisible, boolean friend, boolean naked, int age) {
		return new TargetRules.Candidate(PLAYER, true, untouchable, invisible, friend, naked, age);
	}

	private static TargetRules.Candidate mob(String id, boolean invisible, int age) {
		return new TargetRules.Candidate(id, false, false, invisible, false, false, age);
	}

	@Test
	void onlyChosenTypesCount() {
		TargetRules rules = new TargetRules(Set.of(PLAYER)::contains);
		assertTrue(rules.accepts(player(false, false, false, false, 100)));
		assertFalse(rules.accepts(mob(ZOMBIE, false, 100)));
		TargetRules both = new TargetRules(Set.of(PLAYER, ZOMBIE)::contains);
		assertTrue(both.accepts(mob(ZOMBIE, false, 100)));
	}

	@Test
	void spectatorsAndCreativePlayersNeverCount() {
		TargetRules rules = new TargetRules(id -> true);
		assertFalse(rules.accepts(player(true, false, false, false, 100)));
	}

	@Test
	void friendsOnlySkippedWhenAsked() {
		boolean[] ignore = {false};
		TargetRules rules = new TargetRules(id -> true).ignoreFriends(() -> ignore[0]);
		TargetRules.Candidate friend = player(false, false, true, false, 100);
		assertTrue(rules.accepts(friend));
		ignore[0] = true;
		assertFalse(rules.accepts(friend));
		assertTrue(rules.accepts(player(false, false, false, false, 100)));
	}

	@Test
	void nakedOnlySkippedWhenAskedAndOnlyForPlayers() {
		TargetRules rules = new TargetRules(id -> true).ignoreNaked(() -> true);
		assertFalse(rules.accepts(player(false, false, false, true, 100)));
		assertTrue(rules.accepts(player(false, false, false, false, 100)));
		assertTrue(rules.accepts(new TargetRules.Candidate(ZOMBIE, false, false, false, false, true, 100)));
	}

	@Test
	void invisibleSkippedForEveryTypeWhenAsked() {
		TargetRules rules = new TargetRules(id -> true).ignoreInvisible(() -> true);
		assertFalse(rules.accepts(player(false, true, false, false, 100)));
		assertFalse(rules.accepts(mob(ZOMBIE, true, 100)));
		assertTrue(rules.accepts(mob(ZOMBIE, false, 100)));
		TargetRules allow = new TargetRules(id -> true);
		assertTrue(allow.accepts(mob(ZOMBIE, true, 100)));
	}

	@Test
	void newArrivalsSkippedUntilOldEnough() {
		int[] minimum = {20};
		TargetRules rules = new TargetRules(id -> true).ignoreNew(() -> minimum[0]);
		assertFalse(rules.accepts(mob(ZOMBIE, false, 19)));
		assertTrue(rules.accepts(mob(ZOMBIE, false, 20)));
		minimum[0] = 0;
		assertTrue(rules.accepts(mob(ZOMBIE, false, 0)));
	}

	@Test
	void settingsAreReadWhenAskedNotWhenBuilt() {
		boolean[] ignore = {true};
		TargetRules rules = new TargetRules(id -> true).ignoreInvisible(() -> ignore[0]);
		assertFalse(rules.accepts(mob(ZOMBIE, true, 100)));
		ignore[0] = false;
		assertTrue(rules.accepts(mob(ZOMBIE, true, 100)));
	}
}
