package khangdz.kxhclient.module.combat;

import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.util.Targets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.List;

/** One entity scan per tick, shared by Kill Aura and Aimbot. */
final class TargetSelector {
    private static final double SCAN_RANGE_SQUARED = 12 * 12;

    private final BoolSetting hostiles, passives, players, others, ignoreNamed, ignoreTamed;
    private final List<LivingEntity> candidates = new ArrayList<>();
    private long tick;
    private long scannedAt = -1;

    TargetSelector(BoolSetting hostiles, BoolSetting passives, BoolSetting players, BoolSetting others,
                   BoolSetting ignoreNamed, BoolSetting ignoreTamed) {
        this.hostiles = hostiles;
        this.passives = passives;
        this.players = players;
        this.others = others;
        this.ignoreNamed = ignoreNamed;
        this.ignoreTamed = ignoreTamed;
    }

    void nextTick() {
        tick++;
        candidates.clear(); // never hold entities longer than one tick
    }

    void clear() {
        candidates.clear();
        scannedAt = -1;
    }

    List<LivingEntity> candidates(MinecraftClient client) {
        if (scannedAt != tick || candidates.isEmpty()) {
            scannedAt = tick;
            candidates.clear();
            for (Entity entity : client.world.getEntities()) {
                if (entity != client.player && entity instanceof LivingEntity living
                        && client.player.squaredDistanceTo(living) <= SCAN_RANGE_SQUARED
                        && isValid(client.player, living)) {
                    candidates.add(living);
                }
            }
        }
        return candidates;
    }

    boolean isValid(ClientPlayerEntity self, LivingEntity entity) {
        if (entity.isRemoved() || entity.getHealth() <= 0) return false;
        if (entity instanceof PlayerEntity other) return players.get() && Targets.canAttack(self, other);
        if (!entity.isAlive() || !entity.isAttackable() || entity.isInvisible() || entity.isInvulnerable()) return false;
        if (ignoreNamed.get() && entity.hasCustomName()) return false;
        if (ignoreTamed.get() && entity instanceof TameableEntity pet && pet.isTamed()) return false;
        if (entity instanceof Monster) return hostiles.get();
        if (entity instanceof PassiveEntity) return passives.get();
        return entity instanceof MobEntity && others.get();
    }
}
