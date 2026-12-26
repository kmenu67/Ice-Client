package khangdz.iceclient.module.combat;

import khangdz.iceclient.module.Category;
import khangdz.iceclient.module.Module;
import khangdz.iceclient.module.visual.FreeCam;
import khangdz.iceclient.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Turns the real camera toward a target, so what the server receives is what the player sees.
 * Which entities count as targets follows Kill Aura's filters.
 */
public final class Aimbot extends Module {
    private static final float DEAD_ZONE = 0.5f;

    private final NumberSetting range = add(new NumberSetting("range", "Range", 4.5, 1, 8, 0.5));
    private final NumberSetting fov = add(new NumberSetting("fov", "FOV", 90, 10, 360, 5));
    private final NumberSetting speed = add(new NumberSetting("speed", "Aim speed", 30, 1, 90, 1));
    private final KillAura filters;
    private LivingEntity target;

    public Aimbot(KillAura filters) {
        super("aimbot", "Aimbot", "Turns your camera toward targets", Category.COMBAT);
        this.filters = filters;
    }

    /** The entity being aimed at, or null. */
    LivingEntity target() { return isEnabled() ? target : null; }

    @Override protected void onDisable() { target = null; }
    @Override public void onWorldChange() { target = null; }

    @Override
    public void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        // With Free Cam on, the view on screen is not the player's, so the player is left alone.
        if (client.currentScreen != null || !player.isAlive() || player.isSpectator() || FreeCam.active() != null) {
            target = null;
            return;
        }
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0f);
        double minDot = Math.cos(Math.toRadians(fov.get() / 2)) - 1.0e-6;
        // Keep the current target while it qualifies, otherwise take the one closest to the crosshair.
        if (target == null || target.isRemoved() || score(player, target, eye, look) < minDot) {
            target = null;
            double best = minDot;
            for (Entity entity : client.world.getEntities()) {
                if (entity == player || !(entity instanceof LivingEntity living)) continue;
                double dot = score(player, living, eye, look);
                if (dot >= best) {
                    best = dot;
                    target = living;
                }
            }
        }
        if (target != null) aim(player, eye);
    }

    /** Cosine of the angle to the target, or -2 if it cannot be aimed at. */
    private double score(ClientPlayerEntity player, LivingEntity entity, Vec3d eye, Vec3d look) {
        double max = range.get() * range.get();
        if (player.squaredDistanceTo(entity) > max || !filters.isValid(player, entity) || !player.canSee(entity)) {
            return -2;
        }
        return look.dotProduct(entity.getBoundingBox().getCenter().subtract(eye).normalize());
    }

    private void aim(ClientPlayerEntity player, Vec3d eye) {
        Vec3d to = target.getBoundingBox().getCenter().subtract(eye);
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, flat));
        player.setYaw(player.getYaw() + step(MathHelper.wrapDegrees(yaw - player.getYaw())));
        player.setPitch(MathHelper.clamp(player.getPitch() + step(pitch - player.getPitch()), -90, 90));
    }

    /** Eases toward the goal, capped by the speed setting; tiny errors are ignored to avoid jitter. */
    private float step(float error) {
        if (Math.abs(error) < DEAD_ZONE) return 0;
        float max = (float) speed.get();
        return MathHelper.clamp(error * 0.5f, -max, max);
    }
}
