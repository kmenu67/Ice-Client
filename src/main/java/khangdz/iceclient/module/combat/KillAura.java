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
    private static final float BODY_TURN_SPEED = 0.6f;
    private static final int PENALTY_TICKS = 40;

    // Vanilla servers and most plugins refuse hits beyond the player's own reach.
    private final NumberSetting range = add(new NumberSetting("range", "Range", 3.0, 1.0, 6.0, 0.1)
            .limitedBy(() -> {
                ClientPlayerEntity player = MinecraftClient.getInstance().player;
                return player == null ? 6.0 : player.getEntityInteractionRange();
            }));
    private final BoolSetting hostiles = add(new BoolSetting("hostiles", "Hostile mobs", true));
    private final BoolSetting passives = add(new BoolSetting("passives", "Passive mobs", false));
    private final BoolSetting players = add(new BoolSetting("players", "Players", false));
    private final BoolSetting throughWalls = add(new BoolSetting("through_walls", "Through walls", true));
    private final BoolSetting others = add(new BoolSetting("others", "Other mobs", false));
    private final BoolSetting multi = add(new BoolSetting("multi", "Multi Target", false));
    private final BoolSetting showTarget = add(new BoolSetting("show_target", "Show target", false));

    /** Entity id to the tick it was last hit, used to rotate between targets. */
    private final Map<Integer, Long> lastHit = new HashMap<>();
    /** Targets whose last hit the server did not confirm, with the tick the penalty ends. */
    private final Map<Integer, Long> penalized = new HashMap<>();
    private long ticks;
    private LivingEntity pending;
    private long pendingDeadline;
    private boolean turning;
    private float bodyYaw;
    private Aimbot aimbot;

    public KillAura() {
        super("kill_aura", "Kill Aura", "Attacks targets in range, no aiming needed", Category.COMBAT);
    }

    public void setAimbot(Aimbot value) { aimbot = value; }

    @Override protected void onDisable() { onWorldChange(); }

    @Override
    public void onWorldChange() {
        lastHit.clear();
        penalized.clear();
        pending = null;
        turning = false; // vanilla takes the model back on its next tick
    }

    @Override
    public void tick(MinecraftClient client) {
        ticks++;
        ClientPlayerEntity player = client.player;
        confirm(client);
        if (client.currentScreen != null || !player.isAlive() || player.isSpectator() || player.isUsingItem()) {
            turning = false;
            return;
        }
        LivingEntity target = findTarget(client);
        // While Aimbot steers the real view, vanilla already turns the body.
        if (aimbot != null && aimbot.target() != null) turning = false;
        else turnBody(player, target);
        // A hit during the damage immunity window or before the cooldown does nothing useful.
        if (target == null || target.hurtTime > 0 || player.getAttackCooldownProgress(0.5f) < 1.0f) return;
        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
        lastHit.values().removeIf(time -> ticks - time > 200);
        lastHit.put(target.getId(), ticks);
        pending = target;
        var entry = client.getNetworkHandler().getPlayerListEntry(player.getUuid());
        pendingDeadline = ticks + 8 + (entry == null ? 0 : Math.min(entry.getLatency(), 2000) / 50);
    }

    /** A swing proves nothing: wait for the target to actually react. */
    private void confirm(MinecraftClient client) {
        penalized.values().removeIf(until -> ticks >= until);
        if (pending == null) return;
        boolean hit = pending.hurtTime > 0 || pending.getHealth() <= 0;
        if (!hit && pending.isRemoved()) {
            pending = null;
            return;
        }
        if (!hit && ticks < pendingDeadline) return;
        if (!hit) penalized.put(pending.getId(), ticks + PENALTY_TICKS);
        if (showTarget.get()) {
            client.inGameHud.setOverlayMessage(Text.literal("Aura: " + pending.getName().getString() + " - "
                    + Lang.t(hit ? "hit" : "no damage")), false);
        }
        pending = null;
    }

    private LivingEntity findTarget(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        boolean rotate = multi.get();
        Vec3d eye = player.getEyePos();
        double reach = range.get() * range.get();
        LivingEntity target = null;
        int bestRank = Integer.MAX_VALUE;
        long bestHit = Long.MAX_VALUE;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : client.world.getEntities()) {
            if (entity == player || !(entity instanceof LivingEntity living)) continue;
            Box box = living.getBoundingBox();
            double dx = eye.x - MathHelper.clamp(eye.x, box.minX, box.maxX);
            double dy = eye.y - MathHelper.clamp(eye.y, box.minY, box.maxY);
            double dz = eye.z - MathHelper.clamp(eye.z, box.minZ, box.maxZ);
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance > reach || !isValid(player, living)) continue;
            boolean visible = player.canSee(living);
            if (!visible && !throughWalls.get()) continue;
            // Lower is better: visible first, confirmed before unconfirmed, then ready to take damage.
            int rank = (visible ? 0 : 4) + (penalized.containsKey(living.getId()) ? 2 : 0)
                    + (rotate && living.hurtTime > 0 ? 1 : 0);
            // In single-target mode, hit what Aimbot is looking at.
            if (!rotate && aimbot != null && living == aimbot.target()) rank = -1;
            long hit = rotate ? lastHit.getOrDefault(living.getId(), -1L) : -1L;
            boolean better = rank != bestRank ? rank < bestRank
                    : hit != bestHit ? hit < bestHit : distance < bestDistance;
            if (!better) continue;
            target = living;
            bestRank = rank;
            bestHit = hit;
            bestDistance = distance;
        }
        return target;
    }

    /** Turns only the local model. The camera and the look packets are not touched. */
    private void turnBody(ClientPlayerEntity player, LivingEntity target) {
        if (target == null && !turning) return;
        if (!turning) bodyYaw = player.bodyYaw;
        float goal = player.getYaw();
        if (target != null) {
            goal = (float) (Math.toDegrees(Math.atan2(target.getZ() - player.getZ(),
                    target.getX() - player.getX())) - 90.0);
        }
        float previous = bodyYaw;
        bodyYaw = MathHelper.lerpAngleDegrees(BODY_TURN_SPEED, bodyYaw, goal);
        player.lastBodyYaw = previous;
        player.bodyYaw = bodyYaw;
        player.lastHeadYaw = previous;
        player.headYaw = bodyYaw;
        turning = target != null || Math.abs(MathHelper.wrapDegrees(goal - bodyYaw)) > 2;
    }

    boolean isValid(ClientPlayerEntity self, LivingEntity entity) {
        if (entity instanceof PlayerEntity other) return players.get() && Targets.canAttack(self, other);
        if (!entity.isAlive() || !entity.isAttackable() || entity.isInvisible() || entity.isInvulnerable()) return false;
        if (entity instanceof TameableEntity pet && pet.isTamed()) return false;
        if (entity instanceof Monster) return hostiles.get();
        if (entity instanceof PassiveEntity) return passives.get();
        return entity instanceof MobEntity && others.get();
    }
}
