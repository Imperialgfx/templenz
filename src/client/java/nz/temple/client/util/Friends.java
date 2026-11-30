package nz.temple.client.util;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import nz.temple.TempleNz;
import nz.temple.client.TempleNzClient;
import nz.temple.config.AtomicFiles;
import nz.temple.social.FriendManager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class Friends {
	private static final Gson GSON = new Gson();
	private static FriendManager manager;
	private static volatile int tint = 0xFF4DA3FF;
	private static volatile java.util.Set<java.util.UUID> linked = java.util.Set.of();

	private Friends() {
	}

	public static void linked(java.util.Set<java.util.UUID> accounts) {
		linked = accounts == null ? java.util.Set.of() : java.util.Set.copyOf(accounts);
	}

	public static void attach(FriendManager friends) {
		manager = friends;
		Path file = file();
		if (Files.exists(file)) {
			try {
				List<String> names = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<List<String>>() { }.getType());
				if (names != null) {
					friends.load(names);
				}
			} catch (IOException | RuntimeException e) {
				TempleNzClient.LOGGER.warn("Could not read {}", file, e);
			}
		}
		friends.setOnChange(Friends::save);
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve(TempleNz.MOD_ID).resolve("friends.json");
	}

	private static void save() {
		Path file = file();
		try {
			AtomicFiles.writeString(file, GSON.toJson(new ArrayList<>(manager.all())));
		} catch (IOException e) {
			TempleNzClient.LOGGER.warn("Could not write {}", file, e);
		}
	}

	public static FriendManager manager() {
		return manager;
	}

	public static boolean isFriend(Entity entity) {
		if (!(entity instanceof Player p)) {
			return false;
		}
		java.util.Set<java.util.UUID> accounts = linked;
		return manager != null && manager.isFriend(p.getGameProfile().name()) || !accounts.isEmpty() && accounts.contains(p.getUUID());
	}

	public static int tintFor(Entity entity) {
		return tint != 0 && isFriend(entity) ? tint : 0;
	}

	public static void setTint(int argb) {
		tint = argb;
	}
}
