package khangdz.iceclient.module.visual;

import khangdz.iceclient.module.Category;
import khangdz.iceclient.module.Module;
import khangdz.iceclient.setting.ActionSetting;
import khangdz.iceclient.setting.BoolSetting;
import khangdz.iceclient.setting.NumberSetting;
import khangdz.iceclient.util.Projector;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Shared scanner that marks selected blocks through walls without touching chunk meshes. */
public abstract class BlockHighlighter extends Module {
    private static final int PER_CHUNK_LIMIT = 256;
    private static final int LOOKUPS_PER_TICK = 128;
    private static final int REST_TICKS = 40;
    private static final int CHUNKS_PER_TICK = 2;

    private record Filter(BoolSetting setting, int color, Predicate<String> matches) { }
    private record Hit(int x, int y, int z, int color) { }

    private final NumberSetting distance = add(new NumberSetting("distance", "Chunk distance", 8, 1, 32, 1));
    private final NumberSetting farSize = add(new NumberSetting("far_size", "Far size (px)", 8, 2, 24, 1));
    private final NumberSetting limit = add(new NumberSetting("limit", "Max outlines", 96, 16, 512, 16));
    private final BoolSetting lines = add(new BoolSetting("line", "Line", false));
    private final BoolSetting boxes = add(new BoolSetting("box", "Box", true));
    private final List<Filter> filters = new ArrayList<>();
    private BoolSetting armorStands;

    private final Map<Block, Integer> targets = new IdentityHashMap<>();
    private final Predicate<BlockState> isTarget = state -> targets.containsKey(state.getBlock());
    private final Map<Long, List<Hit>> found = new HashMap<>();
    private final List<Hit> visible = new ArrayList<>();
    private final List<Entity> stands = new ArrayList<>();
    private final Projector projector = new Projector();
    private int[][] offsets = new int[0][];
    private int offsetRadius = -1;
    private int cursor;
    private int ticks;
    private long signature = -1;
    private int restUntil;
    private long lastCenter;

    protected BlockHighlighter(String id, String name, String description) {
        super(id, name, description, Category.VISUAL);
        add(new ActionSetting("Enable All", () -> setAll(true)));
        add(new ActionSetting("Disable All", () -> setAll(false)));
    }

    protected void filter(String id, String name, boolean on, int color, Predicate<String> matches) {
        filters.add(new Filter(add(new BoolSetting(id, name, on)), color, matches));
    }

    protected void armorStandToggle() {
        armorStands = add(new BoolSetting("armor_stand", "Armor Stand", true));
    }

    private void setAll(boolean value) {
        for (Filter f : filters) f.setting().set(value);
        if (armorStands != null) armorStands.set(value);
    }

    @Override protected void onEnable() { signature = -1; }
    @Override protected void onDisable() { clear(); }
    @Override public void onWorldChange() { clear(); signature = -1; }

    private void clear() {
        found.clear();
        visible.clear();
        stands.clear();
        cursor = 0;
        ticks = 0;
        restUntil = 0;
    }

    private void rebuildTargets() {
        targets.clear();
        for (Block block : Registries.BLOCK) {
            String path = Registries.BLOCK.getId(block).getPath();
            for (Filter f : filters) {
                if (f.setting().get() && f.matches().test(path)) targets.put(block, f.color());
            }
        }
    }

    private void rebuildOffsets(int radius) {
        List<int[]> list = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) list.add(new int[] {x, z});
        }
        list.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
        offsets = list.toArray(new int[0][]);
        offsetRadius = radius;
        cursor = 0;
    }

    @Override
    public void tick(MinecraftClient client) {
        int radius = distance.intValue();
        boolean[] states = new boolean[filters.size()];
        for (int i = 0; i < states.length; i++) states[i] = filters.get(i).setting().get();
        long current = Arrays.hashCode(states);
        if (current != signature) {
            signature = current;
            rebuildTargets();
            clear();
        }
        if (radius != offsetRadius) rebuildOffsets(radius);

        ChunkPos center = client.player.getChunkPos();
        long centerKey = ChunkPos.toLong(center.x, center.z);
        if (centerKey != lastCenter) {
            lastCenter = centerKey;
            cursor = 0; // moved: rescan the nearest chunks first
            restUntil = 0;
        }
        // Unloaded chunks are cheap lookups and keep what was seen there earlier.
        for (int looked = 0, scanned = 0; ticks >= restUntil && looked < LOOKUPS_PER_TICK
                && scanned < CHUNKS_PER_TICK && !targets.isEmpty(); looked++) {
            if (cursor >= offsets.length) {
                cursor = 0;
                restUntil = ticks + REST_TICKS;
                found.keySet().removeIf(key -> Math.abs(ChunkPos.getPackedX(key) - center.x) > radius
                        || Math.abs(ChunkPos.getPackedZ(key) - center.z) > radius);
                break;
            }
            int[] offset = offsets[cursor++];
            if (scan(client, center.x + offset[0], center.z + offset[1])) scanned++;
        }
        if (ticks++ % 10 == 0) refreshVisible(client, center, radius);
    }

    private boolean scan(MinecraftClient client, int chunkX, int chunkZ) {
        long key = ChunkPos.toLong(chunkX, chunkZ);
        WorldChunk chunk = client.world.getChunkManager().getWorldChunk(chunkX, chunkZ, false);
        if (chunk == null) return false;
        List<Hit> hits = new ArrayList<>(0);
        ChunkSection[] sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length && hits.size() < PER_CHUNK_LIMIT; i++) {
            ChunkSection section = sections[i];
            if (section.isEmpty() || !section.hasAny(isTarget)) continue;
            int baseY = (client.world.getBottomSectionCoord() + i) << 4;
            for (int index = 0; index < 4096 && hits.size() < PER_CHUNK_LIMIT; index++) {
                int x = index & 15, z = (index >> 4) & 15, y = index >> 8;
                Integer color = targets.get(section.getBlockState(x, y, z).getBlock());
                if (color != null) hits.add(new Hit((chunkX << 4) + x, baseY + y, (chunkZ << 4) + z, color));
            }
        }
        if (hits.isEmpty()) found.remove(key); else found.put(key, hits);
        return true;
    }

    private void refreshVisible(MinecraftClient client, ChunkPos center, int radius) {
        visible.clear();
        // Offsets are sorted nearest first, so stop soon after enough hits are collected.
        double cutoff = -1;
        BlockPos.Mutable probe = new BlockPos.Mutable();
        for (int[] offset : offsets) {
            double away = Math.sqrt(offset[0] * offset[0] + offset[1] * offset[1]);
            if (cutoff >= 0 && away > cutoff) break;
            List<Hit> hits = found.get(ChunkPos.toLong(center.x + offset[0], center.z + offset[1]));
            if (hits == null) continue;
            boolean loaded = client.world.getChunkManager()
                    .getWorldChunk(center.x + offset[0], center.z + offset[1], false) != null;
            for (Hit hit : hits) {
                // Drop blocks mined since the last scan.
                if (loaded && !targets.containsKey(client.world.getBlockState(
                        probe.set(hit.x(), hit.y(), hit.z())).getBlock())) continue;
                visible.add(hit);
            }
            if (cutoff < 0 && visible.size() >= limit.intValue()) cutoff = away + 1.5;
        }
        double px = client.player.getX(), py = client.player.getY(), pz = client.player.getZ();
        visible.sort(Comparator.comparingDouble(h -> square(h.x() - px) + square(h.y() - py) + square(h.z() - pz)));
        if (visible.size() > limit.intValue()) visible.subList(limit.intValue(), visible.size()).clear();

        stands.clear();
        if (armorStands == null || !armorStands.get()) return;
        double max = square(radius * 16.0);
        for (Entity entity : client.world.getEntities()) {
            if (entity instanceof ArmorStandEntity && entity.squaredDistanceTo(client.player) <= max) stands.add(entity);
        }
    }

    private static double square(double v) { return v * v; }

    @Override
    public void render(MinecraftClient client, DrawContext context, float tickDelta) {
        if (!projector.prepare(client, context, tickDelta)) return;
        double minPixels = farSize.get();
        for (Hit h : visible) {
            double x = h.x() + 0.5, y = h.y() + 0.5, z = h.z() + 0.5;
            if (boxes.get()) {
                double half = 0.5 * projector.growth(x, y, z, 1, minPixels);
                projector.box(context, x - half, y - half, z - half, x + half, y + half, z + half, h.color());
            }
            if (lines.get()) projector.tracer(context, x, y, z, h.color());
        }
        for (Entity stand : stands) {
            if (!stand.isAlive()) continue;
            Box b = stand.getBoundingBox();
            double x = (b.minX + b.maxX) / 2, y = (b.minY + b.maxY) / 2, z = (b.minZ + b.maxZ) / 2;
            double grow = projector.growth(x, y, z, b.maxY - b.minY, minPixels) / 2;
            double hx = (b.maxX - b.minX) * grow, hy = (b.maxY - b.minY) * grow, hz = (b.maxZ - b.minZ) * grow;
            if (boxes.get()) projector.box(context, x - hx, y - hy, z - hz, x + hx, y + hy, z + hz, 0xFFFFFFFF);
            if (lines.get()) projector.tracer(context, x, y, z, 0xFFFFFFFF);
        }
    }
}
