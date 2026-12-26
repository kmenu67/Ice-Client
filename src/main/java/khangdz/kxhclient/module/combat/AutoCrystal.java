package khangdz.kxhclient.module.combat;

import khangdz.kxhclient.util.Lang;
import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.NumberSetting;
import khangdz.kxhclient.util.Targets;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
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
    private static final int RETRY_TICKS = 5;
    private static final int FAILURES_BEFORE_PAUSE = 3;
    private static final int BLOCKED_TICKS = 200;

    private final NumberSetting targetRange = add(new NumberSetting("range", "Target range", 6, 2, 12, 0.5));
    private final NumberSetting minHealth = add(new NumberSetting("min_health", "Stop below health", 8, 0, 20, 1));
    private final NumberSetting delay = add(new NumberSetting("delay", "Delay (ticks)", 0, 0, 10, 1));

    private final BoolSetting swapBack = add(new BoolSetting("swap_back", "Swap back", true));

    private final Map<Integer, Long> attacked = new HashMap<>();
    private long ticks;
    /** Positions the server refused, with the tick they may be tried again. */
    private final Map<BlockPos, Long> blocked = new HashMap<>();
    private BlockPos pending;
    private long pendingDeadline;
    private long pauseUntil;
    private int failures;
    private int pauses;
    private PlayerEntity current;
    private int cooldown;

    public AutoCrystal() {
        super("auto_crystal", "Auto Crystal", "Uses Obsidian and End Crystal from your hotbar", Category.COMBAT);
    }

    @Override protected void onEnable() { onWorldChange(); }
    @Override protected void onDisable() { onWorldChange(); }

    @Override
    public void onWorldChange() {
        attacked.clear();
        blocked.clear();
        pending = null;
        current = null;
        pauseUntil = 0;
        failures = 0;
        pauses = 0;
        cooldown = 0;
    }

    @Override
    public void tick(MinecraftClient client) {
        ticks++;
        ClientPlayerEntity player = client.player;
        if (client.currentScreen != null || !player.isAlive() || player.isSpectator() || player.isUsingItem()) return;
        if (!player.canModifyBlocks()) return; // adventure mode
        PlayerInventory inventory = player.getInventory();
        if (findHotbar(inventory, Items.END_CRYSTAL) < 0) {
            if (ticks % 40 == 1) {
                client.inGameHud.setOverlayMessage(Text.literal(Lang.t("Auto Crystal: no End Crystal in hotbar")), false);
            }
            return;
        }
        if (player.getHealth() + player.getAbsorptionAmount() < minHealth.get()) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        resolvePending(client);
        current = findTarget(client);
        if (current == null) return;
        if (!detonate(client, current) && pending == null && ticks >= pauseUntil) place(client, current);
    }

    /** A placement counts only once the server actually spawns the crystal. */
    private void resolvePending(MinecraftClient client) {
        if (pending == null) return;
        BlockPos above = pending.up();
        if (!client.world.getOtherEntities(null, new Box(above), e -> e instanceof EndCrystalEntity).isEmpty()) {
            pending = null;
            failures = 0;
            pauses = 0;
        } else if (ticks >= pendingDeadline) {
            blocked.put(pending, ticks + BLOCKED_TICKS);
            pending = null;
            if (++failures >= FAILURES_BEFORE_PAUSE) {
                failures = 0;
                pauseUntil = ticks + (100L << Math.min(pauses++, 3));
                client.inGameHud.setOverlayMessage(Text.literal(Lang.t("Auto Crystal: cannot place here, pausing")), false);
            }
        }
    }

    private PlayerEntity findTarget(MinecraftClient client) {
        double distance = targetRange.get() * targetRange.get();
        // Stay on the current target while it remains valid.
        if (current != null && !current.isRemoved() && current.getHealth() > 0
                && client.player.squaredDistanceTo(current) <= distance
                && Targets.canAttack(client.player, current)) return current;
        PlayerEntity best = null;
        for (PlayerEntity other : client.world.getPlayers()) {
            double d = client.player.squaredDistanceTo(other);
            if (d <= distance && other.getHealth() > 0 && Targets.canAttack(client.player, other)) {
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
                cooldown = delay.intValue();
            }
            return true;
        }
        return false;
    }

    private void place(MinecraftClient client, PlayerEntity target) {
        blocked.values().removeIf(until -> ticks >= until);
        ClientPlayerEntity player = client.player;
        Vec3d eye = player.getEyePos();
        double reach = player.getBlockInteractionRange();
        BlockPos feet = BlockPos.ofFloored(target.getX(), target.getY(), target.getZ());

        boolean hasObsidian = findHotbar(player.getInventory(), Items.OBSIDIAN) >= 0;
        BlockPos best = null;
        Direction bestSupport = null;
        double bestScore = Double.MAX_VALUE;
        for (int dy = -1; dy <= 0; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos base = feet.add(dx, dy, dz);
                    BlockPos above = base.up();
                    if (blocked.containsKey(base) || client.world.isOutOfHeightLimit(above)
                            || !client.world.getWorldBorder().contains(base)) continue;
                    double score = target.squaredDistanceTo(above.getX() + 0.5, above.getY(), above.getZ() + 0.5);
                    if (score >= bestScore || score > 12
                            || eye.squaredDistanceTo(Vec3d.ofCenter(base)) > reach * reach) continue;
                    if (!client.world.getBlockState(above).isAir() || !client.world.getOtherEntities(null,
                            new Box(above.getX(), above.getY(), above.getZ(),
                                    above.getX() + 1, above.getY() + 2, above.getZ() + 1)).isEmpty()) continue;
                    BlockState state = client.world.getBlockState(base);
                    Direction support = null;
                    if (!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)) {
                        if (!hasObsidian) continue;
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
        int crystalSlot = findHotbar(inventory, Items.END_CRYSTAL);
        int obsidianSlot = findHotbar(inventory, Items.OBSIDIAN);
        if (crystalSlot < 0) return;
        int previous = inventory.getSelectedSlot();
        if (bestSupport != null) {
            inventory.setSelectedSlot(obsidianSlot);
            click(client, best.offset(bestSupport), bestSupport.getOpposite());
        }
        if (client.world.getBlockState(best).isOf(Blocks.OBSIDIAN)
                || client.world.getBlockState(best).isOf(Blocks.BEDROCK)) {
            inventory.setSelectedSlot(crystalSlot);
            click(client, best, Direction.UP);
            pending = best;
            pendingDeadline = ticks + confirmTicks(client);
        } else {
            blocked.put(best, ticks + BLOCKED_TICKS);
        }
        if (swapBack.get()) inventory.setSelectedSlot(previous);
    }

    private static int findHotbar(PlayerInventory inventory, Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (inventory.getStack(slot).isOf(item)) return slot;
        }
        return -1;
    }

    /** Time allowed for the server to answer, based on the current ping. */
    private static int confirmTicks(MinecraftClient client) {
        var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
        return 8 + (entry == null ? 0 : Math.min(entry.getLatency(), 2000) / 50);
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
