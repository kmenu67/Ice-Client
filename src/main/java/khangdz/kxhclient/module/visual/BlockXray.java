package khangdz.kxhclient.module.visual;

public final class BlockXray extends BlockHighlighter {
    public BlockXray() {
        super("block_xray", "Xray Blocks", "Marks containers and other blocks");
        armorStandToggle();
        filter("chest", "Chest", true, 0xFFFFA000, p -> p.equals("chest") || p.equals("trapped_chest"));
        filter("ender_chest", "Ender Chest", true, 0xFFB040FF, p -> p.equals("ender_chest"));
        filter("shulker", "Shulker Box", true, 0xFFFF60C0, p -> p.endsWith("shulker_box"));
        filter("spawner", "Spawner", true, 0xFFFF2060, p -> p.equals("spawner") || p.equals("trial_spawner"));
        filter("hopper", "Hopper", false, 0xFFB0B8C0, p -> p.equals("hopper"));
        filter("piston", "Piston", false, 0xFFC0A060, p -> p.equals("piston"));
        filter("sticky_piston", "Sticky Piston", false, 0xFF80D040, p -> p.equals("sticky_piston"));
    }
}
