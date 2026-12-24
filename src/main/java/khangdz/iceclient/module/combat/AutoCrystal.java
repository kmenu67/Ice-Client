package khangdz.iceclient.module.combat;

import khangdz.iceclient.module.Category;
import khangdz.iceclient.module.Module;
import khangdz.iceclient.setting.NumberSetting;
import khangdz.iceclient.util.Targets;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

public final class AutoCrystal extends Module {
    private static final int OBSIDIAN_SLOT = 0;
    private static final int CRYSTAL_SLOT = 1;
    private static final int RETRY_TICKS = 5;

    private final NumberSetting targetRange = add(new NumberSetting("range", "Target range", 6, 2, 12, 0.5));
    private final NumberSetting minHealth = add(new NumberSetting("min_health", "Stop below health", 8, 0, 20, 1));
    private final NumberSetting delay = add(new NumberSetting("delay", "Delay (ticks)", 0, 0, 10, 1));

    private final Map<Integer, Long> attacked = new HashMap<>();
    private long ticks;
    private long waitUntil;
    private int cooldown;

    public AutoCrystal() {
        super("auto_crystal", "Auto Crystal", "Obsidian in slot 1, End Crystal in slot 2", Category.COMBAT);
    }

    @Override protected void onEnable() { onWorldChange(); }

    @Override
    public void onWorldChange() {
        attacked.clear();
        waitUntil = 0;
        cooldown = 0;
    }

    @Override
    public void tick(MinecraftClient client) {
        ticks++;
        ClientPlayerEntity player = client.player;
        if (client.currentScreen != null || !player.isAlive() || player.isSpectator() || player.isUsingItem()) return;
        PlayerInventory inventory = player.getInventory();
        if (!inventory.getStack(OBSIDIAN_SLOT).isOf(Items.OBSIDIAN)
                || !inventory.getStack(CRYSTAL_SLOT).isOf(Items.END_CRYSTAL)) {
            if (ticks % 40 == 1) {
                client.inGameHud.setOverlayMessage(Text.literal("Auto Crystal: Obsidian slot 1, Crystal slot 2"), false);
            }
            return;
        }
        if (player.getHealth() + player.getAbsorptionAmount() < minHealth.get()) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        PlayerEntity target = findTarget(client);
        if (target == null) return;
        if (!detonate(client, target)) place(client, target);
    }

    private PlayerEntity findTarget(MinecraftClient client) {
        PlayerEntity best = null;
        double distance = targetRange.get() * targetRange.get();
        for (PlayerEntity other : client.world.getPlayers()) {
            double d = client.player.squaredDistanceTo(other);
            if (d <= distance && Targets.canAttack(client.player, other)) {
                best = other;
                distance = d;
            }
        }
        return best;
    }

    /** Returns true if a usable crystal exists, whether it was hit now or is waiting for the server. */
    private boolean detonate(MinecraftClient client, PlayerEntity target) {
        ClientPlayerEntity player = client.player;
        double reach = player.getEntityInteractionRange();
        Vec3d eye = player.getEyePos();
        attacked.values().removeIf(time -> ticks - time >= RETRY_TICKS);
        for (Entity entity : client.world.getEntities()) {
            if (!(entity instanceof EndCrystalEntity) || !entity.isAlive()) continue;
            if (entity.squaredDistanceTo(target) > 36 || entity.squaredDistanceTo(eye) > reach * reach) continue;
            if (!attacked.containsKey(entity.getId())) {
                client.interactionManager.attackEntity(player, entity);
                player.swingHand(Hand.MAIN_HAND);
                attacked.put(entity.getId(), ticks);
                waitUntil = 0;
                cooldown = delay.intValue();
            }
            return true;
        }
        return false;
    }

    private void place(MinecraftClient client, PlayerEntity target) {
        if (ticks < waitUntil) return; // the crystal we placed has not arrived yet
        ClientPlayerEntity player = client.player;
        Vec3d eye = player.getEyePos();
        double reach = player.getBlockInteractionRange();
        BlockPos feet = BlockPos.ofFloored(target.getX(), target.getY(), target.getZ());

        BlockPos best = null;
        Direction bestSupport = null;
        double bestScore = Double.MAX_VALUE;
        for (int dy = -1; dy <= 0; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos base = feet.add(dx, dy, dz);
                    BlockPos above = base.up();
                    double score = target.squaredDistanceTo(above.getX() + 0.5, above.getY(), above.getZ() + 0.5);
                    if (score >= bestScore || score > 12
                            || eye.squaredDistanceTo(Vec3d.ofCenter(base)) > reach * reach) continue;
                    if (!client.world.getBlockState(above).isAir() || !client.world.getOtherEntities(null,
                            new Box(above.getX(), above.getY(), above.getZ(),
                                    above.getX() + 1, above.getY() + 2, above.getZ() + 1)).isEmpty()) continue;
                    BlockState state = client.world.getBlockState(base);
                    Direction support = null;
                    if (!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)) {
                        score += 1; // prefer a base that already exists
                        if (score >= bestScore || !state.isReplaceable()) continue;
                        if (!client.world.getOtherEntities(null, new Box(base),
                                e -> e instanceof LivingEntity || e instanceof EndCrystalEntity).isEmpty()) continue;
                        support = findSupport(client, base);
                        if (support == null) continue;
                    }
                    best = base;
                    bestSupport = support;
                    bestScore = score;
                }
            }
        }
        if (best == null) return;

        PlayerInventory inventory = player.getInventory();
        int previous = inventory.getSelectedSlot();
        if (bestSupport != null) {
            inventory.setSelectedSlot(OBSIDIAN_SLOT);
            click(client, best.offset(bestSupport), bestSupport.getOpposite());
        }
        if (client.world.getBlockState(best).isOf(Blocks.OBSIDIAN)
                || client.world.getBlockState(best).isOf(Blocks.BEDROCK)) {
            inventory.setSelectedSlot(CRYSTAL_SLOT);
            click(client, best, Direction.UP);
            waitUntil = ticks + RETRY_TICKS;
        }
        inventory.setSelectedSlot(previous);
    }

    /** A neighbour that can be clicked without opening a menu. */
    private static Direction findSupport(MinecraftClient client, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos next = pos.offset(direction);
            BlockState state = client.world.getBlockState(next);
            if (!state.isReplaceable() && !state.hasBlockEntity()
                    && state.createScreenHandlerFactory(client.world, next) == null) return direction;
        }
        return null;
    }

    private static void click(MinecraftClient client, BlockPos pos, Direction side) {
        Vec3d hit = Vec3d.ofCenter(pos).add(side.getOffsetX() * 0.5, side.getOffsetY() * 0.5, side.getOffsetZ() * 0.5);
        client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND,
                new BlockHitResult(hit, side, pos, false));
        client.player.swingHand(Hand.MAIN_HAND);
    }
}
