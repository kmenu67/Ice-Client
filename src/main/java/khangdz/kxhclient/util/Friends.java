package khangdz.kxhclient.util;

import java.util.Set;
import java.util.TreeSet;

/** Players the combat modules never target. Stored in the config. */
public final class Friends {
    private static final Set<String> NAMES = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    private Friends() { }

    public static boolean contains(String name) { return NAMES.contains(name); }
    public static Set<String> all() { return NAMES; }

    public static void set(String name, boolean friend) {
        if (friend) NAMES.add(name); else NAMES.remove(name);
    }
}
