package khangdz.kxhclient.module.combat;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Real camera aiming: the player sees exactly the rotation the server receives. */
final class Aim {
    private static final float DEAD_ZONE = 0.5f;

    private Aim() { }

    /** Cosine of the angle between the view and the target's center. */
    static double alignment(ClientPlayerEntity player, LivingEntity target) {
        Vec3d to = target.getBoundingBox().getCenter().subtract(player.getEyePos()).normalize();
        return player.getRotationVec(1.0f).dotProduct(to);
    }

    static boolean isLookingAt(ClientPlayerEntity player, LivingEntity target, double reach) {
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0f);
        Vec3d end = eye.add(look.x * (reach + 1), look.y * (reach + 1), look.z * (reach + 1));
        return target.getBoundingBox().raycast(eye, end).isPresent();
    }

    static void turn(ClientPlayerEntity player, LivingEntity target, double speed, double smoothing) {
        Vec3d to = target.getBoundingBox().getCenter().subtract(player.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
        player.setYaw(player.getYaw() + step(MathHelper.wrapDegrees(yaw - player.getYaw()), speed, smoothing));
        player.setPitch(MathHelper.clamp(
                player.getPitch() + step(pitch - player.getPitch(), speed, smoothing), -90, 90));
    }

    private static float step(float error, double speed, double smoothing) {
        if (Math.abs(error) < DEAD_ZONE) return 0;
        return (float) MathHelper.clamp(error / smoothing, -speed, speed);
    }
}
