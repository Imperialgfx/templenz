package nz.temple.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import nz.temple.TempleNz;
import nz.temple.client.gui.TempleScreen;
import nz.temple.client.hud.HudOverlay;
import nz.temple.client.hud.Notifications;
import nz.temple.client.hud.TargetInfo;
import nz.temple.client.input.KeybindPoller;
import nz.temple.client.modules.client.*;
import nz.temple.client.modules.combat.*;
import nz.temple.client.modules.cosmetic.Spinbot;
import nz.temple.client.modules.movement.*;
import nz.temple.client.modules.player.*;
import nz.temple.client.modules.render.*;
import nz.temple.client.modules.world.*;
import nz.temple.client.render.ChamsLayer;
import nz.temple.client.render.GlassRenderer;
import nz.temple.client.render.Projection;
import nz.temple.client.render.Ui;
import nz.temple.client.render.WorldEsp;
import nz.temple.client.render.streamproof.StreamproofRenderer;
import nz.temple.command.CommandManager;
import nz.temple.config.ConfigManager;
import nz.temple.event.ChatSendEvent;
import nz.temple.event.ChunkEvent;
import nz.temple.event.EventBus;
import nz.temple.event.HudRenderEvent;
import nz.temple.event.PreTickEvent;
import nz.temple.event.ScreenInitEvent;
import nz.temple.event.TickEvent;
import nz.temple.event.TooltipEvent;
import nz.temple.event.WorldJoinEvent;
import nz.temple.event.WorldLeaveEvent;
import nz.temple.event.WorldRenderEvent;
import nz.temple.module.ModuleManager;
import nz.temple.module.Category;
import nz.temple.social.FriendManager;

public final class TempleNzClient implements ClientModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger(TempleNz.NAME);
	private static ModuleManager modules;
	private static nz.temple.module.Module customAnimations;
	private static GlassRenderer glass;
	private static HudOverlay hud;
	private static Notifications notifications;
	private static ConfigManager config;
	private static Ui ui;
	private static MenuModule menuModule;
	private static KeyMapping menuKey;

	public static boolean isMenuKey(net.minecraft.client.input.KeyEvent event) {
		return menuKey != null && menuKey.matches(event);
	}

	public static Notifications notifications() {
		return notifications;
	}

	public static boolean openMenu(Screen returnScreen) {
		if (modules == null || config == null || ui == null || menuModule == null) {
			return false;
		}
		boolean useSimple = MenuModule.simpleMenu();
		if (useSimple) {
			Minecraft.getInstance().gui.setScreen(new nz.temple.client.gui.SimpleScreen(modules, ui, returnScreen, menuModule::scale));
			return true;
		}
		Minecraft.getInstance().gui.setScreen(new TempleScreen(modules, config, ui, menuModule::scale, returnScreen));
		return true;
	}

	public static void openGlassMenu(Screen returnScreen, nz.temple.module.Module module) {
		if (modules == null || config == null || ui == null || menuModule == null) {
			return;
		}
		TempleScreen screen = new TempleScreen(modules, config, ui, menuModule::scale, returnScreen);
		Minecraft.getInstance().gui.setScreen(screen);
		if (module != null) {
			screen.showSettings(module);
		}
	}

	public static void openPopup(Screen returnScreen, String kind) {
		if (modules == null || config == null || ui == null || menuModule == null) {
			return;
		}
		TempleScreen screen = new TempleScreen(modules, config, ui, menuModule::scale, returnScreen);
		Minecraft.getInstance().gui.setScreen(screen);
		screen.popupOnly(kind);
	}

	public static void openHudEditor(Screen returnScreen) {
		openGlassMenu(returnScreen, null);
		if (Minecraft.getInstance().gui.screen() instanceof TempleScreen screen) {
			screen.editHud();
		}
	}

	private static nz.temple.client.render.Fx effects;

	private static String versionLabel;

	public static String versionLabel() {
		if (versionLabel == null) {
			versionLabel = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("templenz")
					.map(c -> "Temple.nz " + c.getMetadata().getVersion().getFriendlyString()).orElse("Temple.nz");
		}
		return versionLabel;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void registerJointed(net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar,
			net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.RegistrationHelper helper) {
		net.minecraft.client.renderer.entity.RenderLayerParent raw = avatar;
		helper.register(new nz.temple.client.render.JointedLimbsLayer(raw));
		helper.register(new nz.temple.client.cosmetic.AnchorLayer(raw));
		helper.register(new nz.temple.client.cosmetic.CustomModelsLayer(raw));
	}

	public static ModuleManager modules() {
		return modules;
	}

	public static <M extends nz.temple.module.Module> M module(Class<M> type) {
		ModuleManager m = modules;
		return m == null ? null : m.get(type);
	}

	public static <E> E post(E event) {
		ModuleManager m = modules;
		return m == null ? event : m.bus().post(event);
	}

	public static boolean listening(Class<?> type) {
		ModuleManager m = modules;
		return m != null && m.bus().hasListeners(type);
	}

	private static final java.util.function.Predicate<Object> TICKING = owner -> !nz.temple.client.util.DetachedCamera.freecam()
			|| !(owner instanceof nz.temple.module.Module m)
			|| m.category() == nz.temple.module.Category.RENDER || m.category() == nz.temple.module.Category.COSMETICS
			|| m.category() == nz.temple.module.Category.CLIENT;

	public record HudFrame(net.minecraft.client.gui.GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker delta) {
	}

	public static nz.temple.module.Module customAnimations() {
		return customAnimations;
	}

	public static Ui ui() {
		return ui;
	}

	public static GlassRenderer glass() {
		return glass;
	}

	public static nz.temple.client.render.Fx effects() {
		return effects;
	}

	public static boolean glassAvailable() {
		return glass != null && glass.available();
	}

	public static int moduleCount() {
		return modules == null ? 0 : modules.all().size();
	}

	public static HudOverlay hud() {
		return hud;
	}

	private static net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement hudLayer(String name, java.util.function.BooleanSupplier wants,
			net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement element) {
		return StreamproofRenderer.hud(name, wants, element);
	}

	private static net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement hudLayer(String name,
			net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement element) {
		return StreamproofRenderer.hud(name, element);
	}

	@Override
	public void onInitializeClient() {
		modules = new ModuleManager(new EventBus());
		wireEvents();
		modules.register(new GlassModule());
		HudModule hudModule = modules.register(new HudModule());
		menuModule = modules.register(new MenuModule());
		modules.register(new nz.temple.client.modules.client.PerformanceModule());
		modules.register(new Privacy()).setEnabled(true);
		modules.register(new nz.temple.client.modules.client.DiscordStatus()).setEnabled(true);
		modules.register(new nz.temple.client.modules.client.AllLegit());
		FriendManager friends = new FriendManager();
		nz.temple.client.util.Friends.attach(friends);

		// render
		modules.register(new Fullbright());
		modules.register(new NoBlockRotation());
		modules.register(new Spoof());
		modules.register(new MotionBlurModule());
		nz.temple.client.render.SkyboxRenderer.register();
		nz.temple.client.render.light.LightingPass.register();
		nz.temple.client.render.WorldPost.register();
		nz.temple.client.render.ScreenFilter.register();
		nz.temple.client.render.MotionBlur.register(modules.get(MotionBlurModule.class)::strength);
		nz.temple.client.render.SceneCopy.register();
		modules.register(new nz.temple.client.modules.render.RealisticWorld());
		nz.temple.client.modules.render.RealisticWater.register();
		nz.temple.client.render.grass.GrassRenderer.register();
		modules.register(new Ambience());
		modules.register(new Chams());
		modules.register(new CrystalChams());
		modules.register(new nz.temple.client.modules.render.HandChams());
		modules.register(new nz.temple.client.modules.render.Skybox());
		modules.register(new nz.temple.client.modules.render.SmoothHotbar());
		modules.register(new nz.temple.client.modules.render.ChatAnimations());
		modules.register(new nz.temple.client.modules.render.Crosshair());
		modules.register(new nz.temple.client.modules.render.CleanView());
		var deathRecovery = modules.register(new nz.temple.client.modules.player.DeathRecovery());
		nz.temple.client.util.DeathLog.register();
		Esp esp = modules.register(new Esp());
		Tracers tracers = modules.register(new Tracers(friends));
		Nametags nametags = modules.register(new Nametags());
		LogoutSpots logoutSpots = modules.register(new LogoutSpots(friends));
		StorageESP storageEsp = modules.register(new StorageESP());
		OreESP oreEsp = modules.register(new OreESP());
		modules.register(new OreSim());
		modules.register(new ChunkFinder());
		modules.register(new SusChunkFinder());
		modules.register(new nz.temple.client.modules.render.LightChanges());
		ItemESP itemEsp = modules.register(new ItemESP());
		modules.register(new nz.temple.client.modules.render.BetterTooltips());
		BlockHighlight blockHighlight = modules.register(new BlockHighlight());
		BlockESP blockEsp = modules.register(new BlockESP());
		modules.register(new Xray());
		modules.register(new Zoom());
		modules.register(new Freecam());
		Freelook freelook = modules.register(new Freelook());
		nz.temple.module.Module attackEffects = modules.register(new nz.temple.client.modules.render.AttackEffects());
		nz.temple.module.Module targetEsp = modules.register(new nz.temple.client.modules.render.TargetEsp());
		nz.temple.module.Module jumpCircles = modules.register(new nz.temple.client.modules.render.JumpCircles());
		nz.temple.module.Module trails = modules.register(new nz.temple.client.modules.render.Trails());
		nz.temple.module.Module deathEffects = modules.register(new nz.temple.client.modules.render.DeathEffects());
		nz.temple.module.Module airEffects = modules.register(new nz.temple.client.modules.render.AirEffects());
		nz.temple.module.Module blockEffects = modules.register(new nz.temple.client.modules.render.BlockEffects());
		modules.register(new PlaceAnimation());
		modules.register(new nz.temple.client.modules.player.FakePlayer());
		modules.register(new nz.temple.client.modules.cosmetic.Knives());
		modules.register(new nz.temple.client.modules.cosmetic.CustomModels());
		modules.register(new nz.temple.client.modules.world.BaritoneModule());
		nz.temple.module.Module placePreview = modules.register(new nz.temple.client.modules.render.PlacePreview());
		nz.temple.module.Module playerAura = modules.register(new nz.temple.client.modules.render.PlayerAura());
		modules.register(new nz.temple.client.modules.cosmetic.Cape());
		nz.temple.module.Module damageEffects = modules.register(new nz.temple.client.modules.render.DamageEffects());
		nz.temple.module.Module footsteps = modules.register(new nz.temple.client.modules.render.Footsteps());
		nz.temple.module.Module projectileTrails = modules.register(new nz.temple.client.modules.render.ProjectileTrails());
		nz.temple.module.Module pickupStreaks = modules.register(new nz.temple.client.modules.render.PickupStreaks());
		nz.temple.module.Module teleportEffects = modules.register(new nz.temple.client.modules.render.TeleportEffects());
		nz.temple.module.Module damageNumbers = modules.register(new nz.temple.client.modules.render.DamageNumbers());
		nz.temple.module.Module hitMarkers = modules.register(new nz.temple.client.modules.render.HitMarkers());
		modules.register(new nz.temple.client.modules.render.HitSounds());
		modules.register(new nz.temple.client.modules.render.Music());
		modules.register(new nz.temple.client.modules.render.ItemPhysics());
		modules.register(new nz.temple.client.modules.render.GlintColor());
		nz.temple.module.Module totemPops = modules.register(new nz.temple.client.modules.render.TotemPops());
		nz.temple.module.Module contrails = modules.register(new nz.temple.client.modules.render.Contrails());
		nz.temple.module.Module aurora = modules.register(new nz.temple.client.modules.render.Aurora());
		nz.temple.module.Module pets = modules.register(new nz.temple.client.modules.cosmetic.Pets());
		modules.register(new nz.temple.client.modules.cosmetic.WalkStyle());
		modules.register(new nz.temple.client.modules.cosmetic.Emotes());
		nz.temple.module.Module breakAnimation = modules.register(new nz.temple.client.modules.cosmetic.BreakAnimation());
		nz.temple.module.Module explosionEffects = modules.register(new nz.temple.client.modules.render.ExplosionEffects());
		modules.register(new nz.temple.client.modules.player.InventoryTweaks());
		nz.temple.module.Module stormEffects = modules.register(new nz.temple.client.modules.render.StormEffects());
		nz.temple.module.Module vitals = modules.register(new nz.temple.client.modules.render.Vitals());
		customAnimations = modules.register(new nz.temple.client.modules.render.CustomAnimations());
		modules.register(new Animations());
		modules.register(new SpawnerNotifier());
		modules.register(new StashFinder());
		Trajectories trajectories = modules.register(new Trajectories());
		modules.register(new Spinbot());

		modules.register(new NoFall());
		modules.register(new Fly());
		// movement
		Speed speed = modules.register(new Speed());
		modules.register(new Step());
		modules.register(new Jesus());
		modules.register(new Spider());
		modules.register(new BoatFly());
		modules.register(new nz.temple.client.modules.movement.ElytraBoost());
		modules.register(new nz.temple.client.modules.movement.EntitySpeed());
		modules.register(new nz.temple.client.modules.movement.FastFall());
		modules.register(new nz.temple.client.modules.movement.FastLadder());
		modules.register(new Glide());
		modules.register(new nz.temple.client.modules.movement.GroundStrafe());
		modules.register(new HighJump());
		modules.register(new nz.temple.client.modules.movement.LongJump());
		modules.register(new Noclip());
		modules.register(new nz.temple.client.modules.movement.NoSlow());
		modules.register(new Parkour());
		modules.register(new nz.temple.client.modules.movement.ReverseStep());
		modules.register(new nz.temple.client.modules.movement.SafeWalk());
		modules.register(new nz.temple.client.modules.movement.Timer());
		Blink blink = modules.register(new Blink());
		modules.register(new nz.temple.client.modules.combat.FakeLag());

		// combat
		KillAura killAura = modules.register(new KillAura());
		modules.register(new CrystalAura());
		modules.register(new AnchorAura());
		modules.register(new nz.temple.client.modules.combat.Macro());
		modules.register(new Surround());
		modules.register(new AutoTrap());
		modules.register(new AutoWeb());
		modules.register(new HoleFiller());
		modules.register(new CoverPlanner());
		modules.register(new TrapEarlyWarning());
		TPAura tpAura = modules.register(new TPAura());
		killAura.addToggleListener(m -> {
			if (m.isEnabled()) {
				tpAura.setEnabled(false);
			}
		});
		tpAura.addToggleListener(m -> {
			if (m.isEnabled()) {
				killAura.setEnabled(false);
			}
		});
		modules.register(new PearlTrap());
		modules.register(new AimAssist());
		modules.register(new BowAimbot());
		modules.register(new AutoBlock());
		modules.register(new nz.temple.client.modules.combat.AutoClicker());
		modules.register(new nz.temple.client.modules.combat.AutoWeapon());
		modules.register(new Criticals());
		modules.register(new ShieldBreaker());
		modules.register(new nz.temple.client.modules.combat.KeepSprint());
		modules.register(new Reach());
		modules.register(new nz.temple.client.modules.combat.AttributeSwap());
		modules.register(new TargetStrafe(killAura, modules.get(TPAura.class), speed));
		modules.register(new nz.temple.client.modules.combat.TriggerBot());
		modules.register(new Velocity());

		modules.register(new AutoEat());
		modules.register(new nz.temple.client.modules.player.AntiAFK());
		modules.register(new nz.temple.client.modules.player.AutoArmor());
		modules.register(new nz.temple.client.modules.player.AutoFish());
		modules.register(new nz.temple.client.modules.player.AutoGapple());
		modules.register(new nz.temple.client.modules.player.AutoLeave());
		modules.register(new nz.temple.client.modules.player.AutoReconnect());
		modules.register(new nz.temple.client.modules.player.AutoMend());
		modules.register(new nz.temple.client.modules.player.AutoRespawn());
		modules.register(new nz.temple.client.modules.player.AutoTool());
		modules.register(new nz.temple.client.modules.player.AutoTotem());
		modules.register(new nz.temple.client.modules.player.AutoWalk());
		modules.register(new nz.temple.client.modules.player.ChestStealer());
		modules.register(new nz.temple.client.modules.player.InventoryManager());
		modules.register(new nz.temple.client.modules.player.MiddleClickFriend()).setEnabled(true);
		modules.register(new nz.temple.client.modules.player.Notifier());
		modules.register(new nz.temple.client.modules.player.Refill());
		modules.register(new nz.temple.client.modules.player.CoordSnapper());
		modules.register(new nz.temple.client.modules.player.KeyPearl());
		modules.register(new PearlFollow());
		modules.register(new nz.temple.client.modules.player.PlayerDetection());
		modules.register(new nz.temple.client.modules.player.DurabilityAlert());
		modules.register(new DonutRegion());
		modules.register(new nz.temple.client.modules.player.StashDisconnect());
		modules.register(new StaffDisplay());

		modules.register(new Nuker());
		modules.register(new nz.temple.client.modules.world.AirPlace());
		modules.register(new nz.temple.client.modules.world.AutoFarm());
		modules.register(new nz.temple.client.modules.world.AutoTunnel());
		modules.register(new nz.temple.client.modules.movement.ElytraAutopilot());
		modules.register(new nz.temple.client.modules.player.AutoRelog());
		modules.register(new nz.temple.client.modules.client.StreamerMode());
		modules.register(new nz.temple.client.modules.client.Streamproof());
		nz.temple.client.modules.render.WaypointsModule waypoints = modules.register(new nz.temple.client.modules.render.WaypointsModule());
		waypoints.setEnabled(true);
		modules.register(new nz.temple.client.modules.render.WorldMap()).setEnabled(true);
		nz.temple.client.map.MapStore.register();
		modules.register(new nz.temple.client.modules.world.BedBreaker());
		modules.register(new Flatten());
		modules.register(new Scaffold());
		// world
		modules.register(new SpeedMine());
		modules.register(new Tower());
		modules.register(new nz.temple.client.modules.world.VeinMiner());
		modules.register(new NoBlockInteract());
		nz.temple.client.util.MovementProfiles.register(modules);

		Projection projection = new Projection();
		projection.register();
		WorldEsp worldEsp = new WorldEsp();
		worldEsp.addSource(esp::collect);
		worldEsp.addSource(storageEsp::collect);
		worldEsp.addSource(storageEsp::collectCarts);
		worldEsp.addSource(oreEsp::collect);
		OreSim oreSim = modules.get(OreSim.class);
		ChunkFinder chunkFinder = modules.get(ChunkFinder.class);
		SusChunkFinder susChunkFinder = modules.get(SusChunkFinder.class);
		nz.temple.client.modules.render.Music music = modules.get(nz.temple.client.modules.render.Music.class);
		worldEsp.addSource(oreSim::collect);
		worldEsp.addSource(chunkFinder::collect);
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> chunkFinder.chunkLoaded(chunk));
		nz.temple.client.util.WorldEvents.onBlockChanged((pos, oldState, newState) -> chunkFinder.blockChanged(pos));
		worldEsp.addSource(susChunkFinder::collect);
		nz.temple.client.modules.render.LightChanges lightChanges = modules.get(nz.temple.client.modules.render.LightChanges.class);
		worldEsp.addSource(lightChanges::collect);
		nz.temple.client.util.WorldEvents.onBlockChanged(lightChanges::blockChanged);
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> susChunkFinder.chunkLoaded(chunk));
		ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> susChunkFinder.chunkUnloaded(chunk));
		nz.temple.client.util.WorldEvents.onBlockChanged((pos, oldState, newState) -> susChunkFinder.blockChanged(pos));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(susChunkFinder::disconnected));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "chunk_finder"), hudLayer("chunk_finder", chunkFinder::isEnabled, (g, delta) -> chunkFinder.render(g, delta, projection)));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "damage_numbers"), hudLayer("damage_numbers", damageNumbers::isEnabled, (g, delta) -> nz.temple.client.util.ModuleHooks.renderHud(damageNumbers, g, delta, projection)));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "hit_markers"), hudLayer("hit_markers", (g, delta) -> nz.temple.client.util.ModuleHooks.renderHud(hitMarkers, g, delta, projection)));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "music_word"), hudLayer("music_word", music::isEnabled, music::renderCrosshair));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "vitals"), hudLayer("vitals", vitals::isEnabled, (g, delta) -> nz.temple.client.util.ModuleHooks.renderHud(vitals, g, delta, projection)));
		HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "letterbox"), hudLayer("letterbox", freelook::renderBars));
		nz.temple.client.modules.cosmetic.Emotes emotes = modules.get(nz.temple.client.modules.cosmetic.Emotes.class);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "emote_wheel"), hudLayer("emote_wheel", (g, delta) -> emotes.renderWheel(g, ui)));
		worldEsp.addSource(itemEsp::collect);
		worldEsp.addSource(blockHighlight::collect);
		worldEsp.addSource(blockEsp::collect);
		worldEsp.addSource(modules.get(CrystalAura.class)::collect);
		worldEsp.addSource(modules.get(AnchorAura.class)::collect);
		worldEsp.addSource(modules.get(Surround.class)::collect);
		worldEsp.addSource(modules.get(AutoTrap.class)::collect);
		worldEsp.addSource(modules.get(AutoWeb.class)::collect);
		worldEsp.addSource(modules.get(HoleFiller.class)::collect);
		worldEsp.addSource(modules.get(CoverPlanner.class)::collect);
		worldEsp.addSource(modules.get(TrapEarlyWarning.class)::collect);
		worldEsp.addSource(blink::collect);
		worldEsp.addSource(modules.get(nz.temple.client.modules.combat.FakeLag.class)::collect);
		worldEsp.addSource(trajectories::collect);
		worldEsp.addSource(modules.get(PearlFollow.class)::collect);
		worldEsp.addSource(modules.get(SpawnerNotifier.class)::collect);
		worldEsp.addSource(modules.get(StashFinder.class)::collect);
		worldEsp.register();
		nz.temple.client.render.Fx fx = new nz.temple.client.render.Fx();
		effects = fx;
		fx.addSource("targetEsp", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(targetEsp, f, partial));
		fx.addSource("jumpCircles", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(jumpCircles, f, partial));
		fx.addSource("trails", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(trails, f, partial));
		fx.addSource("attackEffects", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(attackEffects, f, partial));
		fx.addSource("chunkFinder", modules.get(ChunkFinder.class)::emit);
		fx.addSource("deathEffects", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(deathEffects, f, partial));
		fx.addSource("airEffects", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(airEffects, f, partial));
		fx.addSource("hitMarkers", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(hitMarkers, f, partial));
		fx.addSource("blockEffects", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(blockEffects, f, partial));
		fx.addSource("placePreview", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(placePreview, f, partial));
		fx.addSource("logoutSpots", logoutSpots::emit);
		fx.addSource("playerAura", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(playerAura, f, partial));
		fx.addSource("damageEffects", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(damageEffects, f, partial));
		fx.addSource("footsteps", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(footsteps, f, partial));
		fx.addSource("projectileTrails", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(projectileTrails, f, partial));
		fx.addSource("pickupStreaks", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(pickupStreaks, f, partial));
		fx.addSource("teleportEffects", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(teleportEffects, f, partial));
		fx.addSource("totemPops", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(totemPops, f, partial));
		fx.addSource("crystalChams", modules.get(CrystalChams.class)::emit);
		fx.addSource("contrails", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(contrails, f, partial));
		fx.addSource("aurora", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(aurora, f, partial));
		fx.addSource("WorldEffects", nz.temple.client.render.WorldEffects::emit);
		fx.addSource("pets", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(pets, f, partial));
		fx.addSource("breakAnimation", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(breakAnimation, f, partial));
		fx.addSource("explosionEffects", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(explosionEffects, f, partial));
		fx.addSource("stormEffects", (f, partial) -> nz.temple.client.util.ModuleHooks.emit(stormEffects, f, partial));
		fx.addSource("deathRecovery", deathRecovery::emit);
		fx.addSource("itemEsp", itemEsp::emit);
		fx.addSource("storageEsp", storageEsp::emit);
		fx.addSource("cape", modules.get(nz.temple.client.modules.cosmetic.Cape.class)::emit);
		nz.temple.client.render.GlowBuffer.register();
		nz.temple.client.render.GlowBuffer.addUser(() -> pets != null && pets.isEnabled());
		nz.temple.client.render.GlowBuffer.addUser(() -> nz.temple.client.util.ModuleHooks.glowing(attackEffects));
		nz.temple.client.render.GlowBuffer.addUser(() -> nz.temple.client.util.ModuleHooks.glowing(damageEffects));
		nz.temple.client.render.GlowBuffer.addUser(() -> nz.temple.client.util.ModuleHooks.glowing(trails));
		nz.temple.client.render.GlowBuffer.addUser(nz.temple.client.modules.cosmetic.Look::glowingRecently);
		nz.temple.client.render.GlowBuffer.addUser(() -> {
			Chams c = modules.get(Chams.class);
			if (c != null && c.glowOn()) {
				nz.temple.client.render.GlowBuffer.style(c.glowSpread(), 1f);
				//? if >=26.3 {
				/*return nz.temple.client.render.Fx.bloomDrawnLastFrame();
				*///?} else {
				return true;
				//?}
			}
			return false;
		});
		fx.register();
		new nz.temple.client.render.SnowVolume(() -> nz.temple.client.util.ModuleHooks.snowVolume(airEffects)).register();
		new nz.temple.client.render.snow.SnowDrifts(() -> nz.temple.client.util.ModuleHooks.driftSettings(airEffects)).register();
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> ChamsLayer.register(renderer, helper));
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
				registerJointed(avatar, helper);
			}
		});
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "esp"), hudLayer("esp", esp::isEnabled, (g, delta) -> esp.render(g, delta, projection)));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "petbubble"), hudLayer("petbubble", (g, delta) -> nz.temple.client.util.ModuleHooks.renderPetBubble(pets, g, delta, projection)));
		worldEsp.addLineSource(tracers::collect);
		worldEsp.addLineSource(storageEsp::lines);
		worldEsp.addLineSource(trajectories::lines);
		worldEsp.addLineSource(modules.get(CoverPlanner.class)::lines);
		worldEsp.addLineSource(modules.get(TrapEarlyWarning.class)::lines);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "nametags"), hudLayer("nametags", nametags::isEnabled, (g, delta) -> nametags.render(g, delta, projection)));

		notifications = new Notifications(Util::getMillis, hudModule.notifications::get);
		notifications.setRedirect((title, detail, kind) -> nz.temple.client.util.ModuleHooks.say(pets, title, detail, kind));
		java.util.function.Supplier<GlassRenderer.Params> glassParams = modules.get(GlassModule.class)::params;
		glass = new GlassRenderer(glassParams, () -> notifications.error("Glass", "shader failed, using plain panels"));
		ui = new Ui(glass);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "death_recovery"), hudLayer("death_recovery", deathRecovery::isEnabled, (g, delta) -> deathRecovery.render(g, delta, ui)));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "logout_spots"), hudLayer("logout_spots", logoutSpots::isEnabled, (g, delta) -> logoutSpots.render(g, delta, projection, ui)));
		worldEsp.addLineSource(waypoints::lines);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "waypoints"), hudLayer("waypoints", (g, delta) -> waypoints.render(g, delta, projection, ui)));
		nz.temple.client.util.PlayerHistory.register();

		nz.temple.module.Module.deferHooks();
		ClientLifecycleEvents.CLIENT_STARTED.register(mc -> nz.temple.module.Module.runDeferredHooks(modules.all()));
		config = new ConfigManager(FabricLoader.getInstance().getConfigDir().resolve(TempleNz.MOD_ID), modules, Util::getMillis);
		config.onSaveFailure(e -> LOGGER.error("Could not save config, retrying every {} s", ConfigManager.SAVE_RETRY_MS / 1000, e));
		if (config.load() == ConfigManager.LoadResult.CORRUPT) {
			notifications.error("Config", "was corrupt, defaults loaded (backup kept)");
		}
		nz.temple.setting.ColorSetting.palette(role -> role == 2
				? nz.temple.client.render.Theme.secondary() : nz.temple.client.render.Theme.primary());

		modules.addToggleListener(notifications::toggled);
		modules.addToggleListener(module -> {
			if (!module.isEnabled() && module.disableWarning() != null) {
				notifications.error(module.name() + " off", "servers can detect this client");
			}
		});
		modules.addErrorListener((module, error) -> {
			LOGGER.error("Module {} crashed and was disabled", module.name(), error);
			notifications.error(module.name(), "crashed and was disabled");
		});

		hud = new HudOverlay(ui, modules, hudModule, notifications);
		hud.setTargetSource(() -> targetInfo(killAura));
		hud.setEntitySource(() -> combatTarget(killAura));
		hud.setBlockSource(blockHighlight::info);
		StaffDisplay staffDisplay = modules.get(StaffDisplay.class);
		hud.setStaffSource(staffDisplay::online, staffDisplay::showWhenEmpty, staffDisplay::isEnabled);
		hud.setFriends(friends);
		hud.setConfig(config);
		hud.setProjection(projection);
		notifications.setDarkStyle(() -> hudModule.style.is("Dark"));
		notifications.setSize(() -> hudModule.notificationScale.get() / 100.0);
		var moduleHud = hudLayer("module_hud",
				(g, delta) -> post(new HudRenderEvent<>(new HudFrame(g, delta), delta.getGameTimeDeltaPartialTick(true))));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "module_hud"), (g, delta) -> {
			if (listening(HudRenderEvent.class)) {
				//? if >=26 {
				moduleHud.extractRenderState(g, delta);
				//?} else {
				/*moduleHud.render(g, delta);
				*///?}
			}
		});
		hud.register();

		CommandManager commands = new CommandManager(modules, friends, line -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) {
				nz.temple.client.compat.Players.message(mc.player, Component.literal("§8[§bTemple§8] §r" + line));
			}
		});
		nz.temple.client.util.ClientCommands.register(commands);
		ClientSendMessageEvents.ALLOW_CHAT.register(message -> !commands.handle(message) && !post(new ChatSendEvent(message, false)).isCancelled());
		ClientSendMessageEvents.ALLOW_COMMAND.register(command -> !post(new ChatSendEvent(command, true)).isCancelled());

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "main"));
		menuKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.templenz.menu", nz.temple.client.compat.Input.KEYBOARD, InputConstants.KEY_RSHIFT, category));
		KeybindPoller poller = new KeybindPoller(modules);
		nz.temple.client.gui.PauseMenuButtons.register();
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof TempleScreen || screen instanceof nz.temple.client.gui.SimpleScreen) {
				return;
			}
			net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
				boolean menuScreen = mc.level == null || s instanceof net.minecraft.client.gui.screens.PauseScreen;
				if (!menuScreen || !isMenuKey(event) || mc.gui.screen() != s
						|| s.getFocused() instanceof net.minecraft.client.gui.components.EditBox
						|| s instanceof net.minecraft.client.gui.screens.options.controls.KeyBindsScreen) {
					return true;
				}
				openMenu(s);
				return false;
			});
		});

		ClientTickEvents.START_CLIENT_TICK.register(mc -> nz.temple.client.util.CombatAttacks.beginTick());
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (menuKey.consumeClick()) {
				if (mc.gui.screen() == null) {
					openMenu(null);
				}
			}
			poller.tick(mc);
			nz.temple.client.util.Keys.tick();
			nz.temple.client.util.HitConfirm.tick(mc);
			modules.bus().post(TickEvent.INSTANCE, TICKING);
			try {
				config.tick();
			} catch (RuntimeException e) {
				LOGGER.error("Could not save config", e);
			}
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			if (config.isDirty()) {
				try {
					config.save();
				} catch (RuntimeException e) {
					LOGGER.error("Could not save config on exit", e);
				}
			}
		});
		nz.temple.client.render.ShaderSupport.register();
		nz.temple.client.util.CombatPacketTrace.startLogging();
		LOGGER.info("{} loaded {} modules", TempleNz.NAME, modules.all().size());
	}

	public static void preMovementTick() {
		if (modules != null) {
			modules.bus().post(PreTickEvent.INSTANCE, TICKING);
		}
	}

	private static void wireEvents() {
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> post(WorldJoinEvent.INSTANCE));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(() -> {
			nz.temple.client.util.Rotations.reset();
			nz.temple.client.util.CombatAttacks.reset();
			NoFall.worldLeft();
			post(WorldLeaveEvent.INSTANCE);
		}));
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
			if (listening(ChunkEvent.class)) {
				post(ChunkEvent.loaded(chunk));
			}
		});
		ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
			if (listening(ChunkEvent.class)) {
				post(ChunkEvent.unloaded(chunk));
			}
		});
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> post(new ScreenInitEvent<>(screen, width, height)));
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			if (listening(TooltipEvent.class)) {
				post(new TooltipEvent<>(stack, lines));
			}
		});
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> {
			if (listening(WorldRenderEvent.class)) {
				post(new WorldRenderEvent<>(WorldRenderEvent.Stage.SUBMITS, ctx));
			}
		});
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.AFTER_OPAQUE_TERRAIN.register(ctx -> {
			if (listening(WorldRenderEvent.class)) {
				post(new WorldRenderEvent<>(WorldRenderEvent.Stage.AFTER_OPAQUE_TERRAIN, ctx));
			}
		});
	}

	private static LivingEntity combatTarget(KillAura killAura) {
		LivingEntity target = killAura.target();
		if (target != null) {
			return target;
		}
		BowAimbot bow = modules.get(BowAimbot.class);
		target = bow == null ? null : bow.target();
		return target != null ? target : nz.temple.client.util.CombatTracker.recent(8000);
	}

	private static TargetInfo targetInfo(KillAura killAura) {
		LivingEntity target = combatTarget(killAura);
		Minecraft mc = Minecraft.getInstance();
		if (target == null || mc.player == null) {
			return null;
		}
		PlayerSkin skin = null;
		int ping = 0;
		if (target instanceof AbstractClientPlayer p) {
			skin = p.getSkin();
			if (mc.getConnection() != null) {
				PlayerInfo info = mc.getConnection().getPlayerInfo(p.getUUID());
				if (info != null) {
					ping = info.getLatency();
				}
			}
		}
		return new TargetInfo(target.getName().getString(), skin, target.getHealth(), target.getMaxHealth(),
				(float) mc.player.distanceTo(target), ping);
	}
}
