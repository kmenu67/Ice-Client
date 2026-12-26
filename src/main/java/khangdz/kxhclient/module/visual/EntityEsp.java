package khangdz.kxhclient.module.visual;

import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.NumberSetting;
import khangdz.kxhclient.util.Projector;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Boxes (hitboxes) and tracers for mobs and dropped items. Players have Player ESP. */
public final class EntityEsp extends Module {
    private static final int LIMIT = 128;

    private final BoolSetting hostiles = add(new BoolSetting("hostiles", "Hostile mobs", true));
    private final BoolSetting passives = add(new BoolSetting("passives", "Passive mobs", false));
    private final BoolSetting items = add(new BoolSetting("items", "Dropped items", true));
    private final BoolSetting stands = add(new BoolSetting("stands", "Armor Stand", false));
    private final BoolSetting boxes = add(new BoolSetting("box", "Box", true));
    private final BoolSetting tracers = add(new BoolSetting("tracer", "Line", false));
    private final NumberSetting range = add(new NumberSetting("range", "Range", 48, 8, 128, 8));
    private final Projector projector = new Projector();

    public EntityEsp() {
        super("entity_esp", "Entity ESP", "Outlines mobs and dropped items", Category.VISUAL);
    }

    private int color(Entity e) {
        if (e instanceof Monster) return hostiles.get() ? 0xFFFF4040 : 0;
        if (e instanceof PassiveEntity) return passives.get() ? 0xFF40FF70 : 0;
        if (e instanceof ItemEntity) return items.get() ? 0xFFFFE040 : 0;
        if (e instanceof ArmorStandEntity) return stands.get() ? 0xFFFFFFFF : 0;
        return 0;
    }

    @Override
    public void render(MinecraftClient client, DrawContext context, float tickDelta) {
        if (!projector.prepare(client, context, tickDelta)) return;
        double max = range.get() * range.get();
        int drawn = 0;
        for (Entity entity : client.world.getEntities()) {
            int color = color(entity);
            if (color == 0 || entity.squaredDistanceTo(client.player) > max) continue;
            Vec3d pos = entity.getLerpedPos(tickDelta);
            Box box = entity.getBoundingBox();
            double hx = (box.maxX - box.minX) / 2, hz = (box.maxZ - box.minZ) / 2, h = box.maxY - box.minY;
            if (boxes.get()) projector.box(context, pos.x - hx, pos.y, pos.z - hz, pos.x + hx, pos.y + h, pos.z + hz, color);
            if (tracers.get()) projector.tracer(context, pos.x, pos.y + h / 2, pos.z, color);
            if (++drawn >= LIMIT) break;
        }
    }
}
