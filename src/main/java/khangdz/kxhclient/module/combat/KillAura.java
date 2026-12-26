package khangdz.kxhclient.module.combat;

import khangdz.kxhclient.KxhClient;
import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.CycleSetting;
import khangdz.kxhclient.setting.NumberSetting;
import khangdz.kxhclient.util.Lang;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class KillAura extends Module {
    private static final int ROTATE_BODY = 1;
    private static final int ROTATE_CAMERA = 2;
    private static final int PENALTY_TICKS = 40;
    private static final int SWAP_BACK_TICKS = 10;
    private static final float BODY_TURN_SPEED = 0.6f;

    // Targets
    private final BoolSetting hostiles = add(new BoolSetting("hostiles", "Hostile mobs", true));
    private final BoolSetting passives = add(new BoolSetting("passives", "Passive mobs", false));
    private final BoolSetting players = add(new BoolSetting("players", "Players", false));
    private final BoolSetting others = add(new BoolSetting("others", "Other mobs", false));
    private final BoolSetting ignoreNamed = add(new BoolSetting("ignore_named", "Ignore named", false));
    private final BoolSetting ignoreTamed = add(new BoolSetting("ignore_tamed", "Ignore tamed", true));
    private final CycleSetting priority = add(new CycleSetting("priority", "Priority", 0,
            "Distance", "Health", "Crosshair", "Cycle"));
    private final BoolSetting multi = add(new BoolSetting("multi", "Multi Target", false));
    private final NumberSetting maxTargets = add(new NumberSetting("max_targets", "Max targets", 3, 2, 8, 1));
    // Range. Servers refuse hits beyond the player's own reach.
    private final NumberSetting range = add(new NumberSetting("range", "Range", 3.0, 1.0, 6.0, 0.1)
            .limitedBy(KillAura::reach));
    private final BoolSetting throughWalls = add(new BoolSetting("through_walls", "Through walls", true));
    private final NumberSetting wallRange = add(new NumberSetting("wall_range", "Walls range", 3.0, 1.0, 6.0, 0.1)
            .limitedBy(KillAura::reach));
    // Conditions and timing
    private final BoolSetting onlyClick = add(new BoolSetting("only_click", "Only On Click", false));
    private final BoolSetting onlyLook = add(new BoolSetting("only_look", "Only On Look", false));
    private final BoolSetting pauseOnUse = add(new BoolSetting("pause_on_use", "Pause On Use", true));
    private final NumberSetting hitDelay = add(new NumberSetting("hit_delay", "Hit delay (ticks)", 0, 0, 40, 1));
    private final NumberSetting switchDelay = add(new NumberSetting("switch_delay", "Switch delay (ticks)",
            0, 0, 20, 1));
    // Weapons
    private final BoolSetting weaponOnly = add(new BoolSetting("weapon_only", "Weapons only", false));
    private final BoolSetting swords = add(new BoolSetting("swords", "Swords", true));
    private final BoolSetting axes = add(new BoolSetting("axes", "Axes", true));
    private final BoolSetting maces = add(new BoolSetting("maces", "Maces", true));
    private final BoolSetting tridents = add(new BoolSetting("tridents", "Tridents", false));
    private final BoolSetting autoSwitch = add(new BoolSetting("auto_switch", "Auto switch", false));
    private final BoolSetting swapBack = add(new BoolSetting("swap_back", "Swap back", true));
    // Rotation and display
    private final CycleSetting rotation = add(new CycleSetting("rotation", "Rotation", ROTATE_BODY,
            "None", "Body (local)", "Camera"));
    private final NumberSetting turnSpeed = add(new NumberSetting("turn_speed", "Turn speed", 45, 5, 90, 1));
    private final BoolSetting targetHud = add(new BoolSetting("show_target", "Target HUD", false));

    private final TargetSelector selector =
            new TargetSelector(hostiles, passives, players, others, ignoreNamed, ignoreTamed);
    private final List<LivingEntity> targets = new ArrayList<>();
    /** Entity id to the tick it was last hit. */
    private final Map<Integer, Long> lastHit = new HashMap<>();
    /** Targets whose last hit showed no damage, with the tick the penalty ends. */
    private final Map<Integer, Long> penalized = new HashMap<>();
    private Aimbot aimbot;
    private Consumer<String> onKill;
    private long ticks;
    private long nextAttack;
    private int currentId = -1;
    private LivingEntity shown;
    private LivingEntity pending;
    private long pendingDeadline;
    private String result = "";
    private int previousSlot = -1;
    private int switchedSlot = -1;
    private int idleTicks;
    private boolean turning;
    private float bodyYaw;

    public KillAura() {
        super("kill_aura", "Kill Aura", "Attacks targets in range, no aiming needed", Category.COMBAT);
    }

    private static double reach() {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        return player == null ? 6.0 : player.getEntityInteractionRange();
    }

    public void setAimbot(Aimbot value) { aimbot = value; }
    public void setKillListener(Consumer<String> listener) { onKill = listener; }
    TargetSelector selector() { return selector; }
    public void nextTick() { selector.nextTick(); }

    @Override
    protected void onDisable() {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player != null) restoreSlot(player);
        onWorldChange();
    }

    @Override
    public void onWorldChange() {
        selector.clear();
        targets.clear();
        lastHit.clear();
        penalized.clear();
        shown = null;
        pending = null;
        currentId = -1;
        previousSlot = -1;
        switchedSlot = -1;
        result = "";
        turning = false; // vanilla takes the model back on its next tick
    }

    @Override
    public void tick(MinecraftClient client) {
        ticks++;
        ClientPlayerEntity player = client.player;
        confirm(client);
        shown = null;
        if (client.currentScreen != null || !player.isAlive() || player.isSpectator()
                || pauseOnUse.get() && player.isUsingItem()
                || onlyClick.get() && !client.options.attackKey.isPressed()) {
            turning = false;
            return;
        }

        select(client);
        if (targets.isEmpty()) {
            currentId = -1;
            turnBody(player, null);
            if (++idleTicks >= SWAP_BACK_TICKS && swapBack.get()) restoreSlot(player);
            return;
        }
        idleTicks = 0;
        LivingEntity target = targets.getFirst();
        shown = target;
        if (target.getId() != currentId) {
            if (currentId != -1) nextAttack = Math.max(nextAttack, ticks + switchDelay.intValue());
            currentId = target.getId();
        }
        boolean aimbotAiming = aimbot != null && aimbot.target() != null;
        if (rotation.get() == ROTATE_CAMERA && !aimbotAiming) Aim.turn(player, target, turnSpeed.get(), 1.5);
        if (rotation.get() == ROTATE_BODY && !aimbotAiming) turnBody(player, target);
        else turning = false;

        if (!prepareWeapon(player)) return;
        if (ticks < nextAttack || target.hurtTime > 0 || player.getAttackCooldownProgress(0.5f) < 1.0f) return;
        // In camera mode the hit waits until the view really is on the target.
        if (rotation.get() == ROTATE_CAMERA && !Aim.isLookingAt(player, target, range.get())) return;
        attack(client, target);
    }

    /** Fills the target list, best first. Single mode keeps one entry. */
    private void select(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        penalized.values().removeIf(until -> ticks >= until);
        targets.clear();
        Vec3d eye = player.getEyePos();
        for (LivingEntity living : selector.candidates(client)) {
            double limit = range.get();
            if (!player.canSee(living)) {
                if (!throughWalls.get()) continue;
                limit = Math.min(limit, wallRange.get());
            }
            if (distanceSquared(eye, living) > limit * limit) continue;
            if (onlyLook.get() && !(client.crosshairTarget instanceof EntityHitResult hit
                    && hit.getEntity() == living)) continue;
            targets.add(living);
        }
        if (targets.size() < 2) return;

        Comparator<LivingEntity> order = switch (priority.get()) {
            case 1 -> Comparator.comparingDouble(e -> e.getHealth());
            case 2 -> Comparator.comparingDouble(e -> -Aim.alignment(player, e));
            case 3 -> Comparator.comparingLong(e -> lastHit.getOrDefault(e.getId(), -1L));
            default -> Comparator.comparingDouble(e -> distanceSquared(eye, e));
        };
        // Visible and responsive targets go before hidden or unresponsive ones.
        Comparator<LivingEntity> ranked = Comparator.<LivingEntity>comparingInt(
                e -> (player.canSee(e) ? 0 : 2) + (penalized.containsKey(e.getId()) ? 1 : 0)).thenComparing(order);
        targets.sort(ranked);

        if (multi.get()) {
            // Keep the best few, then take turns: one full-strength hit per cooldown.
            if (targets.size() > maxTargets.intValue()) targets.subList(maxTargets.intValue(), targets.size()).clear();
            targets.sort(Comparator.<LivingEntity>comparingInt(e -> e.hurtTime > 0 ? 1 : 0)
                    .thenComparingLong(e -> lastHit.getOrDefault(e.getId(), -1L)));
        } else if (aimbot != null && targets.remove(aimbot.target())) {
            targets.addFirst(aimbot.target()); // hit what Aimbot is looking at
        }
    }

    private static double distanceSquared(Vec3d eye, LivingEntity entity) {
        Box box = entity.getBoundingBox();
        double dx = eye.x - MathHelper.clamp(eye.x, box.minX, box.maxX);
        double dy = eye.y - MathHelper.clamp(eye.y, box.minY, box.maxY);
        double dz = eye.z - MathHelper.clamp(eye.z, box.minZ, box.maxZ);
        return dx * dx + dy * dy + dz * dz;
    }

    private BoolSetting category(ItemStack stack) {
        String id = Registries.ITEM.getId(stack.getItem()).getPath();
        if (id.endsWith("_sword")) return swords;
        if (id.endsWith("_axe")) return axes;
        if (id.equals("mace")) return maces;
        if (id.equals("trident")) return tridents;
        return null;
    }

    private boolean isAllowedWeapon(ItemStack stack) {
        BoolSetting setting = category(stack);
        return setting != null && setting.get();
    }

    /** Spears attack through their own action, so a normal attack with one would only swing. */
    private static boolean isSpear(ItemStack stack) {
        return Registries.ITEM.getId(stack.getItem()).getPath().endsWith("_spear");
    }

    private boolean prepareWeapon(ClientPlayerEntity player) {
        ItemStack held = player.getMainHandStack();
        if (isAllowedWeapon(held)) return true;
        if (autoSwitch.get() && !KxhClient.totemHoldsHand()) {
            PlayerInventory inventory = player.getInventory();
            for (int slot = 0; slot < 9; slot++) {
                if (!isAllowedWeapon(inventory.getStack(slot))) continue;
                if (previousSlot < 0) previousSlot = inventory.getSelectedSlot();
                switchedSlot = slot;
                inventory.setSelectedSlot(slot);
                return false; // switching restarts the attack cooldown
            }
        }
        return !weaponOnly.get() && !isSpear(held);
    }

    /** Only swaps back if the player has not picked another slot since. */
    private void restoreSlot(ClientPlayerEntity player) {
        if (previousSlot >= 0 && player.getInventory().getSelectedSlot() == switchedSlot) {
            player.getInventory().setSelectedSlot(previousSlot);
        }
        previousSlot = -1;
        switchedSlot = -1;
    }

    private void attack(MinecraftClient client, LivingEntity target) {
        ClientPlayerEntity player = client.player;
        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
        nextAttack = ticks + hitDelay.intValue();
        lastHit.values().removeIf(time -> ticks - time > 200);
        lastHit.put(target.getId(), ticks);
        pending = target;
        var entry = client.getNetworkHandler().getPlayerListEntry(player.getUuid());
        pendingDeadline = ticks + 8 + (entry == null ? 0 : Math.min(entry.getLatency(), 2000) / 50);
    }

    /** The swing proves nothing; watch whether the target reacts. This is a hint, not a server receipt. */
    private void confirm(MinecraftClient client) {
        if (pending == null) return;
        boolean damaged = pending.hurtTime > 0 || pending.getHealth() <= 0;
        if (!damaged && !pending.isRemoved() && ticks < pendingDeadline) return;
        if (damaged) {
            result = "damaged";
            if (pending.getHealth() <= 0 && onKill != null) onKill.accept(pending.getName().getString());
        } else if (!pending.isRemoved()) {
            result = "no damage";
            penalized.put(pending.getId(), ticks + PENALTY_TICKS);
        }
        pending = null;
    }

    /** Turns only the local model. Other players see vanilla rotation. */
    private void turnBody(ClientPlayerEntity player, LivingEntity target) {
        if (rotation.get() != ROTATE_BODY || target == null && !turning) return;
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

    @Override
    public void render(MinecraftClient client, DrawContext context, float tickDelta) {
        if (!targetHud.get() || shown == null || client.currentScreen != null) return;
        String text = shown.getName().getString() + "  " + (int) Math.ceil(shown.getHealth()) + " HP  "
                + Math.round(Math.sqrt(client.player.squaredDistanceTo(shown)) * 10) / 10.0 + "m"
                + (result.isEmpty() ? "" : "  (" + Lang.t(result) + ")");
        int width = client.textRenderer.getWidth(text) + 8;
        int x = (context.getScaledWindowWidth() - width) / 2, y = context.getScaledWindowHeight() / 2 + 16;
        context.fill(x, y, x + width, y + 13, 0x90000000);
        context.drawText(client.textRenderer, text, x + 4, y + 3, 0xFFFFFFFF, true);
    }
}
