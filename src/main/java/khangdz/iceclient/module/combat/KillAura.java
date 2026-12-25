package khangdz.iceclient.module.combat;

import khangdz.iceclient.util.Lang;
import khangdz.iceclient.module.Category;
import khangdz.iceclient.module.Module;
import khangdz.iceclient.setting.BoolSetting;
import khangdz.iceclient.setting.NumberSetting;
import khangdz.iceclient.util.Targets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

public final class KillAura extends Module {
    private final NumberSetting range = add(new NumberSetting("range", "Range", 3.0, 1.0, 6.0, 0.1));
    private final BoolSetting hostiles = add(new BoolSetting("hostiles", "Hostile mobs", true));
    private final BoolSetting passives = add(new BoolSetting("passives", "Passive mobs", false));
    private final BoolSetting players = add(new BoolSetting("players", "Players", false));

    private final BoolSetting throughWalls = add(new BoolSetting("through_walls", "Through walls", true));

    private final BoolSetting others = add(new BoolSetting("others", "Other mobs", false));
    private final BoolSetting multi = add(new BoolSetting("multi", "Multi Target", false));
    private final BoolSetting showTarget = add(new BoolSetting("show_target", "Show target", false));
    /** Entity id to the tick it was last hit, used to rotate between targets. */
    private final Map<Integer, Long> lastHit = new HashMap<>();
    private long ticks;
    private static final float BODY_TURN_SPEED = 0.35f;

    public KillAura() {
        super("kill_aura", "Kill Aura", "Attacks targets in range, no aiming needed", Category.COMBAT);
    }

    @Override protected void onDisable() { lastHit.clear(); }
    @Override public void onWorldChange() { lastHit.clear(); }

    @Override
    public void tick(MinecraftClient client) {
        ticks++;
        ClientPlayerEntity player = client.player;
        if (client.currentScreen != null || !player.isAlive() || player.isSpectator() || player.isUsingItem()) return;
        boolean rotate = multi.get();
        Vec3d eye = player.getEyePos();
        double reach = range.get() * range.get();
        double bestDistance = Double.MAX_VALUE;
        long bestHit = Long.MAX_VALUE;
        boolean bestVisible = false;
        LivingEntity target = null;
        for (Entity entity : client.world.getEntities()) {
            if (entity == player || !(entity instanceof LivingEntity living)) continue;
            Box box = living.getBoundingBox();
            double dx = eye.x - MathHelper.clamp(eye.x, box.minX, box.maxX);
            double dy = eye.y - MathHelper.clamp(eye.y, box.minY, box.maxY);
            double dz = eye.z - MathHelper.clamp(eye.z, box.minZ, box.maxZ);
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance > reach || !isValid(player, living)) continue;
            long hit = rotate ? lastHit.getOrDefault(living.getId(), -1L) : -1L;
            // A target in line of sight always wins over a hidden one, as in 1.0.0.
            boolean visible = player.canSee(living);
            if (!visible && !throughWalls.get()) continue;
            boolean better = target == null || (visible != bestVisible ? visible
                    : hit != bestHit ? hit < bestHit : distance < bestDistance);
            if (!better) continue;
            bestVisible = visible;
            bestHit = hit;
            bestDistance = distance;
            target = living;
        }
        if (target == null) {
            // Visual-only body turn: smoothly return the local model toward the player's view.
            player.bodyYaw = MathHelper.lerpAngleDegrees(BODY_TURN_SPEED, player.bodyYaw, player.getYaw());
            return;
        }

        // Rotate only the local model's body. Camera yaw/pitch and outgoing look packets are untouched.
        Vec3d targetCenter = target.getBoundingBox().getCenter();
        double offsetX = targetCenter.x - player.getX();
        double offsetZ = targetCenter.z - player.getZ();
        float targetYaw = (float) (Math.toDegrees(Math.atan2(offsetZ, offsetX)) - 90.0);
        player.bodyYaw = MathHelper.lerpAngleDegrees(BODY_TURN_SPEED, player.bodyYaw, targetYaw);

        // Keep visual body tracking responsive; only gate the actual hit by vanilla cooldown.
        if (player.getAttackCooldownProgress(0.5f) < 1.0f) return;
        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
        if (showTarget.get()) {
            client.inGameHud.setOverlayMessage(Text.literal("Aura: " + target.getName().getString() + " "
                    + Math.round(Math.sqrt(bestDistance) * 10) / 10.0 + "m" + (bestVisible ? "" : " (" + Lang.t("hidden") + ")")), false);
        }
        lastHit.values().removeIf(time -> ticks - time > 200);
        lastHit.put(target.getId(), ticks);
    }

    private boolean isValid(ClientPlayerEntity self, LivingEntity entity) {
        if (entity instanceof PlayerEntity other) return players.get() && Targets.canAttack(self, other);
        if (!entity.isAlive() || !entity.isAttackable() || entity.isInvisible() || entity.isInvulnerable()) return false;
        if (entity instanceof TameableEntity pet && pet.isTamed()) return false;
        if (entity instanceof Monster) return hostiles.get();
        if (entity instanceof PassiveEntity) return passives.get();
        return entity instanceof MobEntity && others.get();
    }
}
