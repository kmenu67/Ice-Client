package khangdz.kxhclient.module;

public enum Category {
    PLAYER("Player"), COMBAT("Combat"), VISUAL("Visual"), MISC("Misc");

    public final String title;

    Category(String title) { this.title = title; }
}
