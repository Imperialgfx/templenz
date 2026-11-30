package nz.temple.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import nz.temple.setting.EntitySelection;
import nz.temple.util.TargetRules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

public final class TargetFilter {
	private static final String PLAYER = "minecraft:player";

	public enum Distance {
		HITBOX,
		POSITION,
		EYE_TO_POSITION;

		public double squared(LocalPlayer self, Entity entity) {
			return switch (this) {
				case HITBOX -> entity.getBoundingBox().distanceToSqr(self.getEyePosition());
				case POSITION -> entity.distanceToSqr(self);
				case EYE_TO_POSITION -> {
					Vec3 eye = self.getEyePosition();
					yield entity.distanceToSqr(eye.x, eye.y, eye.z);
				}
			};
		}
	}

	private final TargetRules rules;

	private TargetFilter(TargetRules rules) {
		this.rules = rules;
	}

	public static TargetFilter of(EntitySelection types) {
		return new TargetFilter(new TargetRules(types::has));
	}

	public static TargetFilter players() {
		return new TargetFilter(new TargetRules(PLAYER::equals));
	}

	public static TargetFilter living() {
		return new TargetFilter(new TargetRules(id -> true));
	}

	public TargetFilter ignoreFriends(BooleanSupplier ignore) {
		rules.ignoreFriends(ignore);
		return this;
	}

	public TargetFilter ignoreFriends() {
		return ignoreFriends(() -> true);
	}

	public TargetFilter ignoreInvisible(BooleanSupplier ignore) {
		rules.ignoreInvisible(ignore);
		return this;
	}

	public TargetFilter ignoreNaked(BooleanSupplier ignore) {
		rules.ignoreNaked(ignore);
		return this;
	}

	public TargetFilter ignoreNew(IntSupplier ticks) {
		rules.ignoreNew(ticks);
		return this;
	}

	public boolean accepts(LocalPlayer self, Entity entity) {
		if (!(entity instanceof LivingEntity living) || living == self || !living.isAlive() || living.isDeadOrDying()) {
			return false;
		}
		Player p = living instanceof Player player ? player : null;
		return rules.accepts(new TargetRules.Candidate(Entities.id(living), p != null,
				p != null && (p.isSpectator() || p.isCreative()), living.isInvisible(), p != null && Friends.isFriend(p),
				p != null && naked(p), living.tickCount));
	}

	public List<LivingEntity> within(LocalPlayer self, double range) {
		return within(self, range, Distance.HITBOX);
	}

	public List<LivingEntity> within(LocalPlayer self, double range, Distance distance) {
		List<LivingEntity> out = new ArrayList<>();
		if (Minecraft.getInstance().level == null) {
			return out;
		}
		double rangeSq = range * range;
		for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
			if (accepts(self, entity) && distance.squared(self, entity) <= rangeSq) {
				out.add((LivingEntity) entity);
			}
		}
		out.sort(Comparator.comparingDouble(e -> distance.squared(self, e)));
		return out;
	}

	public LivingEntity nearest(LocalPlayer self, double range) {
		return nearest(self, range, Distance.HITBOX);
	}

	public LivingEntity nearest(LocalPlayer self, double range, Distance distance) {
		List<LivingEntity> list = within(self, range, distance);
		return list.isEmpty() ? null : list.get(0);
	}

	public static boolean naked(Player p) {
		return p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
				&& p.getItemBySlot(EquipmentSlot.LEGS).isEmpty() && p.getItemBySlot(EquipmentSlot.FEET).isEmpty();
	}
}
