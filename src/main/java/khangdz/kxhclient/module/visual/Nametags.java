package khangdz.kxhclient.module.visual;

import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.NumberSetting;
import khangdz.kxhclient.util.Friends;
import khangdz.kxhclient.util.Projector;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Larger player labels with health and distance, visible through walls. */
public final class Nametags extends Module {
    private final BoolSetting health = add(new BoolSetting("health", "Health", true));
    private final BoolSetting distance = add(new BoolSetting("show_distance", "Distance", true));
    private final NumberSetting scale = add(new NumberSetting("scale", "Size", 1.0, 0.5, 2.0, 0.1));
    private final Projector projector = new Projector();

    public Nametags() {
        super("nametags", "Nametags", "Shows names and health of players", Category.VISUAL);
    }

    @Override
    public void render(MinecraftClient client, DrawContext context, float tickDelta) {
        if (!projector.prepare(client, context, tickDelta)) return;
        for (PlayerEntity other : client.world.getPlayers()) {
            if (other == client.player || !other.isAlive() || other.isSpectator()) continue;
            Vec3d pos = other.getLerpedPos(tickDelta);
            if (!projector.project(pos.x, pos.y + other.getHeight() + 0.5, pos.z)) continue;
            String name = other.getName().getString();
            String text = name
                    + (health.get() ? "  " + (int) Math.ceil(other.getHealth()) + " HP" : "")
                    + (distance.get() ? "  " + (int) client.player.distanceTo(other) + "m" : "");
            int width = client.textRenderer.getWidth(text);
            var matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(projector.screenX(), projector.screenY());
            matrices.scale((float) scale.get(), (float) scale.get());
            context.fill(-width / 2 - 2, -11, width / 2 + 2, 0, 0x90000000);
            context.drawText(client.textRenderer, text, -width / 2, -9,
                    Friends.contains(name) ? 0xFF40FF70 : 0xFFFFFFFF, true);
            matrices.popMatrix();
        }
    }
}
