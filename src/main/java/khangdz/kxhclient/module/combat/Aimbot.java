package khangdz.kxhclient.module.combat;

import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.module.visual.FreeCam;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.ColorSetting;
import khangdz.kxhclient.setting.CycleSetting;
import khangdz.kxhclient.setting.NumberSetting;
import khangdz.kxhclient.util.Projector;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;

/** Turns the real camera toward a target inside the FOV cone. Target types follow Kill Aura's filters. */
public final class Aimbot extends Module {
    private static final int SEGMENTS = 64;
    private static final float[] COS = new float[SEGMENTS + 1];
    private static final float[] SIN = new float[SEGMENTS + 1];

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = 2 * Math.PI * i / SEGMENTS;
            COS[i] = (float) Math.cos(angle);
            SIN[i] = (float) Math.sin(angle);
        }
    }

    private final NumberSetting range = add(new NumberSetting("range", "Range", 4.5, 1, 8, 0.5));
    private final NumberSetting fov = add(new NumberSetting("fov", "FOV", 90, 10, 360, 5));
    private final NumberSetting speed = add(new NumberSetting("speed", "Aim speed", 30, 1, 90, 1));
    private final NumberSetting smoothing = add(new NumberSetting("smoothing", "Smoothing", 2, 1, 10, 0.5));
    private final CycleSetting priority = add(new CycleSetting("priority", "Priority", 0,
            "Crosshair", "Distance", "Health"));
    private final BoolSetting showFov = add(new BoolSetting("show_fov", "Show FOV", true));
    private final ColorSetting color = add(new ColorSetting("fov_color", "FOV color", 0xFFFFFF));
    private final NumberSetting opacity = add(new NumberSetting("fov_opacity", "FOV opacity %", 60, 10, 100, 5));
    private final Projector projector = new Projector();
    private final KillAura killAura;
    private LivingEntity target;

    public Aimbot(KillAura killAura) {
        super("aimbot", "Aimbot", "Turns your camera toward targets", Category.COMBAT);
        this.killAura = killAura;
    }

    /** The entity being aimed at, or null. */
    LivingEntity target() { return isEnabled() ? target : null; }

    @Override protected void onDisable() { onWorldChange(); }

    @Override
    public void onWorldChange() {
        target = null;
        killAura.selector().clear();
    }

    @Override
    public void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        // With Free Cam on, the view on screen is not the player's, so the player is left alone.
        if (client.currentScreen != null || !player.isAlive() || player.isSpectator() || FreeCam.active() != null) {
            target = null;
            return;
        }
        double minDot = Math.cos(Math.toRadians(fov.get() / 2)) - 1.0e-6;
        // Keep the current target while it still qualifies.
        if (target == null || !qualifies(client, target, minDot)) {
            target = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity living : killAura.selector().candidates(client)) {
                if (!qualifies(client, living, minDot)) continue;
                double score = switch (priority.get()) {
                    case 1 -> player.squaredDistanceTo(living);
                    case 2 -> living.getHealth();
                    default -> -Aim.alignment(player, living);
                };
                if (score < best) {
                    best = score;
                    target = living;
                }
            }
        }
        if (target != null) Aim.turn(player, target, speed.get(), smoothing.get());
    }

    private boolean qualifies(MinecraftClient client, LivingEntity entity, double minDot) {
        ClientPlayerEntity player = client.player;
        return killAura.selector().isValid(player, entity)
                && player.squaredDistanceTo(entity) <= range.get() * range.get()
                && Aim.alignment(player, entity) >= minDot && player.canSee(entity);
    }

    @Override
    public void render(MinecraftClient client, DrawContext context, float tickDelta) {
        double half = fov.get() / 2;
        // A cone of 180 degrees or more covers the whole view, so there is no circle to draw.
        if (!showFov.get() || client.currentScreen != null || FreeCam.active() != null || half >= 90
                || !projector.prepare(client, context, tickDelta)) return;
        // A cone around the view axis projects to a circle of radius focal * tan(half angle).
        float radius = (float) (projector.focal() * Math.tan(Math.toRadians(half)));
        float cx = context.getScaledWindowWidth() / 2f, cy = context.getScaledWindowHeight() / 2f;
        int argb = ((int) Math.round(opacity.get() * 2.55) << 24) | color.get();
        for (int i = 0; i < SEGMENTS; i++) {
            projector.line(context, cx + COS[i] * radius, cy + SIN[i] * radius,
                    cx + COS[i + 1] * radius, cy + SIN[i + 1] * radius, argb);
        }
    }
}
