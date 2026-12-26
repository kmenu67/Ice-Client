package khangdz.kxhclient.util;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;

public final class Targets {
    private Targets() { }

    /** False for self, allies, creative, spectator, invulnerable and invisible players. */
    public static boolean canAttack(ClientPlayerEntity self, PlayerEntity other) {
        return other != self && !Friends.contains(other.getName().getString()) && other.isAlive() && other.isAttackable() && !other.isInvisible()
                && !other.isInvulnerable() && !other.isCreative() && !other.isSpectator()
                && !self.isTeammate(other) && self.shouldDamagePlayer(other);
    }
}
