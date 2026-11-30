package nz.temple.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import nz.temple.util.HotbarSlots;

import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

public final class Hotbar {
	public static final int SIZE = HotbarSlots.SIZE;

	private Hotbar() {
	}

	public static int menuSlot(int slot) {
		return HotbarSlots.menuSlot(slot);
	}

	public static int selected(Player player) {
		return player.getInventory().getSelectedSlot();
	}

	public static ItemStack item(Player player, int slot) {
		return player.getInventory().getItem(slot);
	}

	public static int find(LocalPlayer player, Predicate<ItemStack> test) {
		for (int i = 0; i < SIZE; i++) {
			if (test.test(item(player, i))) {
				return i;
			}
		}
		return -1;
	}

	public static int find(LocalPlayer player, String... itemPaths) {
		return find(player, Place.item(itemPaths));
	}

	public static int findBest(LocalPlayer player, ToDoubleFunction<ItemStack> score, double atLeast) {
		return findBest(player, score, atLeast, 0);
	}

	public static int findBest(LocalPlayer player, ToDoubleFunction<ItemStack> score, double atLeast, double margin) {
		int best = -1;
		double bestScore = atLeast;
		for (int i = 0; i < SIZE; i++) {
			double s = score.applyAsDouble(item(player, i));
			if (s > bestScore + margin) {
				bestScore = s;
				best = i;
			}
		}
		return best;
	}

	public static Swap swap(LocalPlayer player, int slot) {
		return swap(player, slot, false);
	}

	public static Swap swap(LocalPlayer player, int slot, boolean tellServer) {
		Swap swap = new Swap(selected(player), tellServer);
		player.getInventory().setSelectedSlot(slot);
		return swap;
	}

	public static Swap remember(LocalPlayer player) {
		return new Swap(selected(player), false);
	}

	public static Swap swap(LocalPlayer player, Swap current, int slot) {
		if (current != null && current.open()) {
			player.getInventory().setSelectedSlot(slot);
			return current;
		}
		return swap(player, slot);
	}

	public static void restore(Swap swap) {
		if (swap != null) {
			swap.close();
		}
	}

	public static void restoreIfChanged(Swap swap) {
		if (swap != null) {
			swap.closeIfChanged();
		}
	}

	public static final class Swap implements AutoCloseable {
		private final int previous;
		private final boolean tellServer;
		private boolean done;

		private Swap(int previous, boolean tellServer) {
			this.previous = previous;
			this.tellServer = tellServer;
		}

		public int previous() {
			return previous;
		}

		public boolean open() {
			return !done;
		}

		public void keep() {
			done = true;
		}

		public void closeIfChanged() {
			LocalPlayer player = Minecraft.getInstance().player;
			if (!done && player != null && selected(player) == previous) {
				done = true;
				return;
			}
			close();
		}

		@Override
		public void close() {
			if (done) {
				return;
			}
			done = true;
			LocalPlayer player = Minecraft.getInstance().player;
			if (player == null) {
				return;
			}
			player.getInventory().setSelectedSlot(previous);
			if (tellServer) {
				player.connection.send(new ServerboundSetCarriedItemPacket(previous));
			}
		}
	}
}
