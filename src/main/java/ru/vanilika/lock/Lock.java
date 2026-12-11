package ru.vanilika.lock;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;

public class Lock {

    public String world;
    public int x, y, z;
    public final UUID owner;
    public String ownerName;
    public Mode mode;
    /** Журнал последних открытий чужими игроками (не сохраняется) */
    public final Deque<String> log = new ArrayDeque<>();

    public Lock(String world, int x, int y, int z, UUID owner, String ownerName, Mode mode) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.owner = owner;
        this.ownerName = ownerName;
        this.mode = mode;
    }

    public String key() {
        return world + ":" + x + ":" + y + ":" + z;
    }

    public void record(String line) {
        log.addFirst(line);
        while (log.size() > 8) log.removeLast();
    }
}
