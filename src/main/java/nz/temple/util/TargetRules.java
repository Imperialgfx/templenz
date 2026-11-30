package nz.temple.util;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Predicate;

public final class TargetRules {
	public record Candidate(String typeId, boolean player, boolean untouchable, boolean invisible, boolean friend,
			boolean naked, int age) {
	}

	private final Predicate<String> types;
	private BooleanSupplier ignoreFriends = () -> false;
	private BooleanSupplier ignoreInvisible = () -> false;
	private BooleanSupplier ignoreNaked = () -> false;
	private IntSupplier ignoreNew = () -> 0;

	public TargetRules(Predicate<String> types) {
		this.types = types;
	}

	public TargetRules ignoreFriends(BooleanSupplier ignore) {
		ignoreFriends = ignore;
		return this;
	}

	public TargetRules ignoreInvisible(BooleanSupplier ignore) {
		ignoreInvisible = ignore;
		return this;
	}

	public TargetRules ignoreNaked(BooleanSupplier ignore) {
		ignoreNaked = ignore;
		return this;
	}

	public TargetRules ignoreNew(IntSupplier ticks) {
		ignoreNew = ticks;
		return this;
	}

	public boolean accepts(Candidate c) {
		if (!types.test(c.typeId())) {
			return false;
		}
		if (c.player() && (c.untouchable() || ignoreFriends.getAsBoolean() && c.friend()
				|| ignoreNaked.getAsBoolean() && c.naked())) {
			return false;
		}
		if (ignoreInvisible.getAsBoolean() && c.invisible()) {
			return false;
		}
		return c.age() >= ignoreNew.getAsInt();
	}
}
