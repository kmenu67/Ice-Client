package khangdz.kxhclient.util;

import java.util.ArrayDeque;
import java.util.Iterator;

/** Short on-screen messages, bounded to a few entries. */
public final class Notify {
    public record Entry(String text, long expires) { }

    private static final ArrayDeque<Entry> ENTRIES = new ArrayDeque<>();

    private Notify() { }

    public static void push(String text) {
        if (ENTRIES.size() >= 5) ENTRIES.removeFirst();
        ENTRIES.addLast(new Entry(text, System.currentTimeMillis() + 2500));
    }

    public static Iterator<Entry> current() {
        while (!ENTRIES.isEmpty() && ENTRIES.peekFirst().expires() < System.currentTimeMillis()) ENTRIES.removeFirst();
        return ENTRIES.iterator();
    }

    public static void clear() { ENTRIES.clear(); }
}
