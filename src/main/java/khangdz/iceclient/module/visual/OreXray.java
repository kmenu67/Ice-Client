package khangdz.iceclient.module.visual;

public final class OreXray extends BlockHighlighter {
    public OreXray() {
        super("xray", "Xray Ores", "Marks selected ores through walls");
        filter("diamond", "Diamond Ore", true, 0xFF40F0FF, p -> p.endsWith("diamond_ore"));
        filter("debris", "Ancient Debris", true, 0xFFC06040, p -> p.equals("ancient_debris"));
        filter("emerald", "Emerald Ore", true, 0xFF30FF60, p -> p.endsWith("emerald_ore"));
        filter("gold", "Gold Ore", false, 0xFFFFE040, p -> p.endsWith("gold_ore"));
        filter("iron", "Iron Ore", false, 0xFFE0B090, p -> p.endsWith("iron_ore"));
        filter("redstone", "Redstone Ore", false, 0xFFFF3030, p -> p.endsWith("redstone_ore"));
        filter("lapis", "Lapis Ore", false, 0xFF3060FF, p -> p.endsWith("lapis_ore"));
        filter("copper", "Copper Ore", false, 0xFFFF8040, p -> p.endsWith("copper_ore"));
        filter("coal", "Coal Ore", false, 0xFF909090, p -> p.endsWith("coal_ore"));
    }
}
