package khangdz.kxhclient.module.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.module.visual.FreeCam;
import khangdz.kxhclient.setting.ActionSetting;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.CycleSetting;
import khangdz.kxhclient.setting.NumberSetting;
import khangdz.kxhclient.util.Items2;
import khangdz.kxhclient.util.Lang;
import khangdz.kxhclient.util.Notify;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Mines whitelisted blocks that are in reach and in sight, using the normal breaking actions. */
public final class AutoMine extends Module {
    private record Filter(BoolSetting setting, Predicate<String> matches) { }

    private final CycleSetting mode = add(new CycleSetting("mode", "Mining mode", 1, "Single Block", "Continuous"));
    private final CycleSetting order = add(new CycleSetting("order", "Priority", 0, "Distance", "Crosshair"));
    private final NumberSetting range = add(new NumberSetting("range", "Range", 4.5, 1, 6, 0.5));
    private final BoolSetting unbreakable = add(new BoolSetting("unbreakable", "Ignore unbreakable", true));
    private final BoolSetting autoTool = add(new BoolSetting("auto_tool", "Auto tool", true));
    private final BoolSetting swapBack = add(new BoolSetting("swap_back", "Swap back", true));
    private final BoolSetting stopFull = add(new BoolSetting("stop_full", "Stop when full", true));
    private final BoolSetting pauseUse = add(new BoolSetting("pause_on_use", "Pause On Use", true));
    private final List<Filter> filters = new ArrayList<>();

    private BlockPos target;
    private Direction side;
    private int previousSlot = -1;

    public AutoMine() {
        super("auto_mine", "Auto Mine", "Mines selected blocks within reach", Category.WORLD);
        add(new ActionSetting("Disable All", () -> filters.forEach(f -> f.setting().set(false))));
        filter("mine_stone", "Stone", p -> p.equals("stone") || p.equals("cobblestone") || p.equals("deepslate"));
        filter("mine_ores", "Ores", p -> p.endsWith("_ore") || p.equals("ancient_debris"));
        filter("mine_logs", "Logs", p -> p.endsWith("_log") || p.endsWith("_stem"));
        filter("mine_dirt", "Dirt and grass", p -> p.equals("dirt") || p.equals("grass_block"));
        filter("mine_sand", "Sand and gravel", p -> p.equals("sand") || p.equals("red_sand") || p.equals("gravel"));
        filter("mine_netherrack", "Netherrack", p -> p.equals("netherrack"));
        filter("mine_obsidian", "Obsidian", p -> p.equals("obsidian"));
    }

    private void filter(String id, String name, Predicate<String> matches) {
        filters.add(new Filter(add(new BoolSetting(id, name, id.equals("mine_ores"))), matches));
    }

    /** True while this module owns the breaking progress, so vanilla must not cancel it. */
    public boolean isMining() { return isEnabled() && target != null; }

    @Override protected void onDisable() { stop(MinecraftClient.getInstance()); }

    @Override
    public void onWorldChange() {
        target = null;
        previousSlot = -1;
    }

    private void stop(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null) {
            onWorldChange();
            return;
        }
        if (target != null) client.interactionManager.cancelBlockBreaking();
        target = null;
        if (swapBack.get() && previousSlot >= 0) client.player.getInventory().setSelectedSlot(previousSlot);
        previousSlot = -1;
    }

    private boolean matches(BlockState state, BlockPos pos, MinecraftClient client) {
        if (state.isAir() || unbreakable.get() && state.getHardness(client.world, pos) < 0) return false;
        String path = Registries.BLOCK.getId(state.getBlock()).getPath();
        for (Filter f : filters) {
            if (f.setting().get() && f.matches().test(path)) return true;
        }
        return false;
    }

    /** The face that can be seen from the eye, or null if the block is hidden or out of reach. */
    private Direction visibleSide(MinecraftClient client, BlockPos pos) {
        Vec3d eye = client.player.getEyePos();
        Vec3d center = Vec3d.ofCenter(pos);
        double reach = Math.min(range.get(), client.player.getBlockInteractionRange());
        if (eye.squaredDistanceTo(center) > reach * reach) return null;
        BlockHitResult hit = client.world.raycast(new RaycastContext(eye, center,
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, client.player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) ? hit.getSide() : null;
    }

    private void find(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0f);
        BlockPos origin = BlockPos.ofFloored(eye.x, eye.y, eye.z);
        int r = (int) Math.ceil(range.get());
        double best = Double.MAX_VALUE;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    // Never dig the block being stood on.
                    if (pos.equals(player.getBlockPos().down())) continue;
                    if (!matches(client.world.getBlockState(pos), pos, client)) continue;
                    Vec3d to = Vec3d.ofCenter(pos).subtract(eye);
                    double score = order.get() == 1 ? -look.dotProduct(to.normalize()) : to.lengthSquared();
                    if (score >= best) continue;
                    Direction face = visibleSide(client, pos);
                    if (face == null) continue;
                    best = score;
                    target = pos.toImmutable();
                    side = face;
                }
            }
        }
    }

    @Override
    public void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (client.currentScreen != null || !player.isAlive() || player.isSpectator() || !player.canModifyBlocks()
                || FreeCam.active() != null || client.options.attackKey.isPressed()
                || pauseUse.get() && player.isUsingItem()) {
            if (target != null) stop(client);
            return;
        }
        if (stopFull.get() && player.getInventory().getEmptySlot() < 0) {
            Notify.push(Lang.t("Auto Mine: inventory full"));
            setEnabled(false);
            return;
        }
        if (target != null) {
            if (!matches(client.world.getBlockState(target), target, client)) {
                target = null; // mined or replaced
                if (mode.get() == 0) {
                    setEnabled(false);
                    return;
                }
            } else {
                side = visibleSide(client, target);
                if (side == null) {
                    client.interactionManager.cancelBlockBreaking();
                    target = null;
                }
            }
        }
        if (target == null) find(client);
        if (target == null) {
            if (previousSlot >= 0) stop(client);
            return;
        }
        if (autoTool.get()) {
            int slot = Items2.bestTool(player.getInventory(), client.world.getBlockState(target));
            if (slot >= 0) {
                if (previousSlot < 0) previousSlot = player.getInventory().getSelectedSlot();
                player.getInventory().setSelectedSlot(slot);
            }
        }
        if (client.interactionManager.updateBlockBreakingProgress(target, side)) player.swingHand(Hand.MAIN_HAND);
    }
}
