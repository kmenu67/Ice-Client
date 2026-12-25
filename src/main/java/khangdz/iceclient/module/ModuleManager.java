package khangdz.iceclient.module;

import khangdz.iceclient.hud.KeystrokesWidget;
import khangdz.iceclient.hud.TextWidget;
import khangdz.iceclient.module.combat.AutoCrystal;
import khangdz.iceclient.module.combat.KillAura;
import khangdz.iceclient.module.misc.HudModule;
import khangdz.iceclient.module.misc.LanguageModule;
import khangdz.iceclient.module.player.AutoTotem;
import khangdz.iceclient.module.visual.PlayerEsp;
import khangdz.iceclient.module.visual.BlockHighlighter;
import khangdz.iceclient.module.visual.BlockXray;
import khangdz.iceclient.module.visual.FreeCam;
import khangdz.iceclient.module.visual.OreXray;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public final class ModuleManager {
    private static final Logger LOG = LoggerFactory.getLogger("ICE CLIENT");
    private final AutoTotem autoTotem = new AutoTotem();
    private final List<Module> modules = List.of(autoTotem, new KillAura(), new AutoCrystal(), new OreXray(),
            new BlockXray(), new PlayerEsp(), new FreeCam(),
            new HudModule(new TextWidget("coordinates", "Coordinates", 1, 2, client -> client.player == null ? "XYZ: -" :
                    "XYZ: " + (int) Math.floor(client.player.getX()) + " / " + (int) Math.floor(client.player.getY())
                            + " / " + (int) Math.floor(client.player.getZ())), "Shows your position"),
            new HudModule(new TextWidget("fps", "FPS", 1, 9, client -> "FPS: " + client.getCurrentFps()),
                    "Shows frames per second"),
            new HudModule(new KeystrokesWidget(), "Shows pressed keys"), new LanguageModule());
    private Object lastWorld;

    public AutoTotem autoTotem() { return autoTotem; }

    public boolean needsStableView() {
        for (Module m : modules) {
            if (m.isEnabled() && (m instanceof BlockHighlighter || m instanceof PlayerEsp || m instanceof FreeCam)) {
                return true;
            }
        }
        return false;
    }

    public List<Module> all() { return modules; }

    public void tick(MinecraftClient client) {
        if (client.world != lastWorld) {
            lastWorld = client.world;
            for (Module m : modules) m.onWorldChange();
        }
        if (client.world == null || client.player == null || client.interactionManager == null) return;
        for (Module m : modules) {
            if (!m.isEnabled()) continue;
            try {
                m.tick(client);
            } catch (RuntimeException e) {
                LOG.error("Disabling {} after an error", m.name, e);
                m.setEnabled(false);
            }
        }
    }

    public void render(MinecraftClient client, DrawContext context, float tickDelta) {
        // A world may have changed since the last tick: never draw stale data.
        if (client.world != lastWorld) return;
        for (Module m : modules) {
            if (m.isEnabled()) m.render(client, context, tickDelta);
        }
    }
}
