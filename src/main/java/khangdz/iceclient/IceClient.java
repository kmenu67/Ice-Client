package khangdz.iceclient;

import khangdz.iceclient.util.Lang;
import khangdz.iceclient.config.ConfigManager;
import khangdz.iceclient.gui.ClickGuiScreen;
import khangdz.iceclient.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class IceClient implements ClientModInitializer {
    public static final String ID = "iceclient";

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

    @Override
    public void onInitializeClient() {
        ModuleManager modules = new ModuleManager();
        ConfigManager config = new ConfigManager(modules);
        config.load();
        activeModules = modules;
        activeConfig = config;

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(ID, "main"));
        KeyBinding openGui = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.iceclient.gui", GLFW.GLFW_KEY_RIGHT_SHIFT, category));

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
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(modules::leaveWorld));

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> config.save());
    }
}
