package khangdz.kxhclient.module;

import khangdz.kxhclient.hud.KeystrokesWidget;
import khangdz.kxhclient.hud.TextWidget;
import khangdz.kxhclient.module.combat.Aimbot;
import khangdz.kxhclient.module.combat.AutoClick;
import khangdz.kxhclient.module.combat.AutoWeapon;
import khangdz.kxhclient.module.misc.FriendsModule;
import khangdz.kxhclient.module.misc.Notifications;
import khangdz.kxhclient.module.misc.Profiles;
import khangdz.kxhclient.module.player.AutoEat;
import khangdz.kxhclient.module.player.AutoTool;
import khangdz.kxhclient.module.player.InventoryManager;
import khangdz.kxhclient.module.visual.EntityEsp;
import khangdz.kxhclient.module.visual.Nametags;

import khangdz.kxhclient.module.combat.AutoCrystal;
import khangdz.kxhclient.module.combat.KillAura;
import khangdz.kxhclient.module.misc.HudModule;
import khangdz.kxhclient.module.misc.LanguageModule;
import khangdz.kxhclient.module.player.AutoTotem;
import khangdz.kxhclient.module.visual.PlayerEsp;
import khangdz.kxhclient.module.visual.BlockHighlighter;
import khangdz.kxhclient.module.visual.BlockXray;
import khangdz.kxhclient.module.visual.FreeCam;
import khangdz.kxhclient.module.visual.OreXray;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public final class ModuleManager {
    private static final Logger LOG = LoggerFactory.getLogger("KXH Client");
    private final AutoTotem autoTotem = new AutoTotem();
    private final KillAura killAura = new KillAura();
    private final Aimbot aimbot = new Aimbot(killAura);
    private final AutoCrystal autoCrystal = new AutoCrystal();
    private final Notifications notifications = new Notifications();
    private final List<Module> modules = List.of(autoTotem, new AutoTool(), new AutoEat(), new InventoryManager(),
            aimbot, killAura, new AutoWeapon(), new AutoClick(), new EntityEsp(), new Nametags(), notifications,
            new FriendsModule(), new Profiles(), autoCrystal, new OreXray(),
            new BlockXray(), new PlayerEsp(), new FreeCam(),
            new HudModule(new TextWidget("coordinates", "Coordinates", 1, 2, client -> client.player == null ? "XYZ: -" :
                    "XYZ: " + (int) Math.floor(client.player.getX()) + " / " + (int) Math.floor(client.player.getY())
                            + " / " + (int) Math.floor(client.player.getZ())), "Shows your position"),
            new HudModule(new TextWidget("fps", "FPS", 1, 9, client -> "FPS: " + client.getCurrentFps()),
                    "Shows frames per second"),
            new HudModule(new KeystrokesWidget(), "Shows pressed keys"), new LanguageModule());
    private Object lastWorld;

    public ModuleManager() {
        killAura.setAimbot(aimbot);
        killAura.setKillListener(notifications::killed);
        for (Module m : modules) {
            if (m != notifications) m.listen(changed -> notifications.module(changed.name, changed.isEnabled()));
        }
    }

    public void onEntitySpawn(Entity entity) { autoCrystal.onEntitySpawn(entity); }

    public AutoTotem autoTotem() { return autoTotem; }

    public void onChunkLoaded(int chunkX, int chunkZ) {
        for (Module m : modules) {
            if (m instanceof BlockHighlighter highlighter) highlighter.onChunkLoaded(chunkX, chunkZ);
        }
    }

    public void onBlockChanged(BlockPos pos, BlockState state) {
        for (Module m : modules) {
            if (m instanceof BlockHighlighter highlighter) highlighter.onBlockChanged(pos, state);
        }
    }

    /** Releases everything tied to the world that was just left. */
    public void leaveWorld() {
        lastWorld = null;
        for (Module m : modules) m.onWorldChange();
    }

    public boolean needsStableView() {
        for (Module m : modules) {
            if (m.isEnabled() && (m instanceof BlockHighlighter || m instanceof PlayerEsp || m instanceof EntityEsp
                    || m instanceof Nametags || m instanceof FreeCam)) {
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
        killAura.nextTick();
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
