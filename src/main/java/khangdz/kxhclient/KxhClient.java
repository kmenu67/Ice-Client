package khangdz.kxhclient;

import khangdz.kxhclient.util.Lang;
import khangdz.kxhclient.config.ConfigManager;
import khangdz.kxhclient.gui.ClickGuiScreen;
import khangdz.kxhclient.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class KxhClient implements ClientModInitializer {
    public static final String ID = "kxhclient";

    private static ModuleManager activeModules;
    private static ConfigManager activeConfig;

    /** Toggles modules bound to a key, only while playing (no screen open). */
    public static void onModuleKey(long window, int key) {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        if (activeModules == null || client.player == null || client.currentScreen != null
                || window != client.getWindow().getHandle()) return;
        for (var module : activeModules.all()) {
            if (module.key().get() != key || !module.toggleable()) continue;
            module.setEnabled(!module.isEnabled());
            activeConfig.markDirty();
            client.inGameHud.setOverlayMessage(net.minecraft.text.Text.literal(
                    Lang.t(module.name) + ": " + Lang.t(module.isEnabled() ? "ON" : "OFF")), false);
        }
    }

    public static boolean needsStableView() {
        return activeModules != null && activeModules.needsStableView();
    }

    public static void markConfigDirty() {
        if (activeConfig != null) activeConfig.markDirty();
    }

    public static void onInventoryPacket() {
        if (activeModules != null) {
            activeModules.autoTotem().onInventoryPacket(net.minecraft.client.MinecraftClient.getInstance());
        }
    }

    public static void onBlockChanged(net.minecraft.util.math.BlockPos pos, net.minecraft.block.BlockState state) {
        if (activeModules != null) activeModules.onBlockChanged(pos, state);
    }

    public static void onTotemPop() {
        if (activeModules != null) {
            activeModules.autoTotem().onTotemPop(net.minecraft.client.MinecraftClient.getInstance());
        }
    }

    public static boolean totemSwapPending() {
        return activeModules != null && activeModules.autoTotem().isBusy();
    }

    public static boolean totemHoldsHand() {
        return activeModules != null && activeModules.autoTotem().holdsMainHand();
    }

    public static void importOldConfig() {
        activeConfig.importOld();
    }

    public static void saveProfile(int slot) {
        activeConfig.saveProfile(slot);
    }

    public static void loadProfile(int slot) {
        activeConfig.loadProfile(slot);
    }

    @Override
    public void onInitializeClient() {
        ModuleManager modules = new ModuleManager();
        ConfigManager config = new ConfigManager(modules);
        config.load();
        activeModules = modules;
        activeConfig = config;

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(ID, "main"));
        KeyBinding openGui = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.kxhclient.gui", GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGui.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new ClickGuiScreen(modules, config));
            }
            modules.tick(client);
            config.tick();
        });

        HudElementRegistry.addLast(Identifier.of(ID, "overlay"), (context, tickCounter) -> {
            var client = net.minecraft.client.MinecraftClient.getInstance();
            if (client.player == null || client.world == null || client.options.hudHidden) return;
            modules.render(client, context, tickCounter.getTickProgress(false));
        });

        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) ->
                modules.onChunkLoaded(chunk.getPos().x, chunk.getPos().z));
        ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> modules.onEntitySpawn(entity));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(modules::leaveWorld));

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> config.save());
    }
}
