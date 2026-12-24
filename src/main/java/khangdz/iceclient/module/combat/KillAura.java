package khangdz.iceclient.module.combat;

import khangdz.iceclient.module.Category;
import khangdz.iceclient.module.Module;
import khangdz.iceclient.setting.BoolSetting;
import khangdz.iceclient.setting.NumberSetting;
import khangdz.iceclient.util.Targets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class KillAura extends Module {
    private final NumberSetting range = add(new NumberSetting("range", "Range", 3.0, 1.0, 6.0, 0.1));
    private final BoolSetting hostiles = add(new BoolSetting("hostiles", "Hostile mobs", true));
    private final BoolSetting passives = add(new BoolSetting("passives", "Passive mobs", false));
    private final BoolSetting players = add(new BoolSetting("players", "Players", false));

    private final BoolSetting throughWalls = add(new BoolSetting("through_walls", "Through walls", true));

    public KillAura() {
        super("kill_aura", "Kill Aura", "Attacks the nearest target in range", Category.COMBAT);
    }

    @Override
    public void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (client.currentScreen != null || !player.isAlive() || player.isSpectator() || player.isUsingItem()) return;
        if (player.getAttackCooldownProgress(0.5f) < 1.0f) return;

        Vec3d eye = player.getEyePos();
        double best = range.get() * range.get();
        LivingEntity target = null;
        for (Entity entity : client.world.getEntities()) {
            if (entity == player || !(entity instanceof LivingEntity living) || !isValid(player, living)) continue;
            Box box = living.getBoundingBox();
            double dx = eye.x - MathHelper.clamp(eye.x, box.minX, box.maxX);
            double dy = eye.y - MathHelper.clamp(eye.y, box.minY, box.maxY);
            double dz = eye.z - MathHelper.clamp(eye.z, box.minZ, box.maxZ);
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance <= best && (throughWalls.get() || player.canSee(living))) {
                best = distance;
                target = living;
            }
        }
        if (target == null) return;
        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
    }

    private boolean isValid(ClientPlayerEntity self, LivingEntity entity) {
        if (entity instanceof PlayerEntity other) return players.get() && Targets.canAttack(self, other);
        if (!entity.isAlive() || !entity.isAttackable() || entity.isInvisible() || entity.isInvulnerable()) return false;
        if (entity instanceof TameableEntity pet && pet.isTamed()) return false;
        if (entity instanceof Monster) return hostiles.get();
        return entity instanceof PassiveEntity && passives.get();
    }
}
