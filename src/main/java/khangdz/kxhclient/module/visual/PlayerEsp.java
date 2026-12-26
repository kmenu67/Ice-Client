package khangdz.kxhclient.module.visual;

import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.ColorSetting;
import khangdz.kxhclient.util.Projector;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class PlayerEsp extends Module {
    private final BoolSetting boxes = add(new BoolSetting("box", "Box ESP", true));
    private final BoolSetting lines = add(new BoolSetting("line", "Line ESP", true));
    private final ColorSetting color = add(new ColorSetting("color", "Color", 0xFFFFFF));
    private final Projector projector = new Projector();

    public PlayerEsp() {
        super("player_esp", "Player ESP", "Shows boxes and lines to players through walls", Category.VISUAL);
    }

    @Override
    public void render(MinecraftClient client, DrawContext context, float tickDelta) {
        if (!projector.prepare(client, context, tickDelta)) return;
        int argb = color.argb();
        for (PlayerEntity other : client.world.getPlayers()) {
            if (other == client.player || !other.isAlive() || other.isSpectator()) continue;
            Vec3d pos = other.getLerpedPos(tickDelta);
            Box box = other.getBoundingBox();
            double halfX = (box.maxX - box.minX) / 2, halfZ = (box.maxZ - box.minZ) / 2;
            double height = box.maxY - box.minY;
            if (boxes.get()) {
                projector.box(context, pos.x - halfX, pos.y, pos.z - halfZ,
                        pos.x + halfX, pos.y + height, pos.z + halfZ, argb);
            }
            if (lines.get()) projector.tracer(context, pos.x, pos.y + height / 2, pos.z, argb);
        }
    }
}
