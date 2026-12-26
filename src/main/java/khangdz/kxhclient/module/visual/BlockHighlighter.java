package khangdz.kxhclient.module.visual;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.ActionSetting;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.NumberSetting;
import khangdz.kxhclient.util.Projector;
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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Marks selected blocks through walls without touching chunk meshes. A chunk is scanned when it
 * loads or the selection changes; single block changes then update the cache directly.
 */
public abstract class BlockHighlighter extends Module {
    private static final int SCAN_LIMIT = 256;
    private static final int UPDATE_LIMIT = 512;
    private static final int CHUNKS_PER_TICK = 2;

    private record Filter(BoolSetting setting, int color, Predicate<String> matches) { }
    private record Hit(int x, int y, int z, int color, double distance) { }

    private final NumberSetting distance = add(new NumberSetting("distance", "Chunk distance", 8, 1, 32, 1));
    private final NumberSetting farSize = add(new NumberSetting("far_size", "Far size (px)", 8, 2, 24, 1));
    private final NumberSetting limit = add(new NumberSetting("limit", "Max outlines", 96, 16, 512, 16));
    private final BoolSetting lines = add(new BoolSetting("line", "Line", false));
    private final BoolSetting boxes = add(new BoolSetting("box", "Box", true));
    private final List<Filter> filters = new ArrayList<>();
    private BoolSetting armorStands;

    private final Map<Block, Integer> targets = new IdentityHashMap<>();
    private final Predicate<BlockState> isTarget = state -> targets.containsKey(state.getBlock());
    /** Chunk key to (packed block position to color). */
    private final Long2ObjectOpenHashMap<Long2IntOpenHashMap> found = new Long2ObjectOpenHashMap<>();
    private final LongLinkedOpenHashSet queue = new LongLinkedOpenHashSet();
    /** Chunks already scanned or waiting in the queue. */
    private final LongOpenHashSet known = new LongOpenHashSet();
    private final List<Hit> visible = new ArrayList<>();
    private final List<Entity> stands = new ArrayList<>();
    private final Projector projector = new Projector();
    private int[][] offsets = new int[0][];
    private int radius = -1;
    private int signature;
    private int ticks;
    private int centerX, centerZ;
    private BlockPos sortedAt = BlockPos.ORIGIN;
    private boolean stale;
    private boolean started;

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

    @Override protected void onEnable() { clear(); }
    @Override protected void onDisable() { clear(); }
    @Override public void onWorldChange() { clear(); }

    private void clear() {
        found.clear();
        queue.clear();
        known.clear();
        visible.clear();
        stands.clear();
        started = false;
        stale = true;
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

    private void rebuildOffsets() {
        List<int[]> list = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) list.add(new int[] {x, z});
        }
        list.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
        offsets = list.toArray(new int[0][]);
    }

    private boolean inRange(int chunkX, int chunkZ) {
        return Math.abs(chunkX - centerX) <= radius && Math.abs(chunkZ - centerZ) <= radius;
    }

    private boolean outOfRange(long key) {
        return !inRange(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key));
    }

    /** Queues loaded chunks that were never scanned, nearest first. */
    private void enqueueArea(MinecraftClient client) {
        for (int[] offset : offsets) {
            int x = centerX + offset[0], z = centerZ + offset[1];
            long key = ChunkPos.toLong(x, z);
            if (!known.contains(key) && client.world.getChunkManager().getWorldChunk(x, z, false) != null) {
                known.add(key);
                queue.add(key);
            }
        }
    }

    public void onChunkLoaded(int chunkX, int chunkZ) {
        if (!isEnabled() || !started || targets.isEmpty() || !inRange(chunkX, chunkZ)) return;
        long key = ChunkPos.toLong(chunkX, chunkZ);
        known.add(key);
        queue.add(key);
    }

    public void onBlockChanged(BlockPos pos, BlockState state) {
        if (!isEnabled() || !started || targets.isEmpty()) return;
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        if (!inRange(chunkX, chunkZ)) return;
        long key = ChunkPos.toLong(chunkX, chunkZ);
        Long2IntOpenHashMap hits = found.get(key);
        int color = targets.getOrDefault(state.getBlock(), 0);
        if (color != 0) {
            if (hits == null) found.put(key, hits = new Long2IntOpenHashMap());
            if (hits.size() < UPDATE_LIMIT && hits.put(pos.asLong(), color) != color) stale = true;
        } else if (hits != null && hits.remove(pos.asLong()) != 0) {
            stale = true;
            if (hits.isEmpty()) found.remove(key);
        }
    }

    @Override
    public void tick(MinecraftClient client) {
        ticks++;
        boolean[] states = new boolean[filters.size()];
        for (int i = 0; i < states.length; i++) states[i] = filters.get(i).setting().get();
        int current = Arrays.hashCode(states);
        int wanted = distance.intValue();
        ChunkPos center = client.player.getChunkPos();
        boolean moved = center.x != centerX || center.z != centerZ;
        centerX = center.x;
        centerZ = center.z;

        if (!started || current != signature || wanted != radius) {
            clear();
            signature = current;
            radius = wanted;
            rebuildTargets();
            rebuildOffsets();
            started = true;
            if (!targets.isEmpty()) enqueueArea(client);
        } else if (moved) {
            if (found.keySet().removeIf((long key) -> outOfRange(key))) stale = true;
            known.removeIf((long key) -> outOfRange(key));
            queue.removeIf((long key) -> outOfRange(key));
            if (!targets.isEmpty()) enqueueArea(client);
        }

        for (int i = 0; i < CHUNKS_PER_TICK && !queue.isEmpty(); i++) scan(client, queue.removeFirstLong());

        BlockPos at = client.player.getBlockPos();
        if (stale && ticks % 2 == 0 || ticks % 10 == 0 && !at.isWithinDistance(sortedAt, 2)) refreshVisible(client);
        if (ticks % 10 == 0) refreshStands(client);
    }

    private void scan(MinecraftClient client, long key) {
        int chunkX = ChunkPos.getPackedX(key), chunkZ = ChunkPos.getPackedZ(key);
        WorldChunk chunk = client.world.getChunkManager().getWorldChunk(chunkX, chunkZ, false);
        if (chunk == null) {
            known.remove(key); // the load event will queue it again
            return;
        }
        Long2IntOpenHashMap hits = new Long2IntOpenHashMap();
        ChunkSection[] sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length && hits.size() < SCAN_LIMIT; i++) {
            ChunkSection section = sections[i];
            if (section.isEmpty() || !section.hasAny(isTarget)) continue;
            int baseY = (client.world.getBottomSectionCoord() + i) << 4;
            for (int index = 0; index < 4096 && hits.size() < SCAN_LIMIT; index++) {
                int x = index & 15, z = (index >> 4) & 15, y = index >> 8;
                int color = targets.getOrDefault(section.getBlockState(x, y, z).getBlock(), 0);
                if (color != 0) hits.put(BlockPos.asLong((chunkX << 4) + x, baseY + y, (chunkZ << 4) + z), color);
            }
        }
        if (hits.isEmpty()) {
            if (found.remove(key) != null) stale = true;
        } else {
            found.put(key, hits);
            stale = true;
        }
    }

    private void refreshVisible(MinecraftClient client) {
        stale = false;
        sortedAt = client.player.getBlockPos();
        visible.clear();
        double px = client.player.getX(), py = client.player.getY(), pz = client.player.getZ();
        // Offsets are sorted nearest first, so stop soon after enough hits are collected.
        double cutoff = -1;
        for (int[] offset : offsets) {
            double away = Math.sqrt(offset[0] * offset[0] + offset[1] * offset[1]);
            if (cutoff >= 0 && away > cutoff) break;
            Long2IntOpenHashMap hits = found.get(ChunkPos.toLong(centerX + offset[0], centerZ + offset[1]));
            if (hits == null) continue;
            for (Long2IntMap.Entry entry : hits.long2IntEntrySet()) {
                long pos = entry.getLongKey();
                int x = BlockPos.unpackLongX(pos), y = BlockPos.unpackLongY(pos), z = BlockPos.unpackLongZ(pos);
                visible.add(new Hit(x, y, z, entry.getIntValue(),
                        square(x - px) + square(y - py) + square(z - pz)));
            }
            if (cutoff < 0 && visible.size() >= limit.intValue()) cutoff = away + 1.5;
        }
        visible.sort(Comparator.comparingDouble(Hit::distance));
        if (visible.size() > limit.intValue()) visible.subList(limit.intValue(), visible.size()).clear();
    }

    private void refreshStands(MinecraftClient client) {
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
