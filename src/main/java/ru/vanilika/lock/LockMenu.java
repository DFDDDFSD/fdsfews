package ru.vanilika.lock;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class LockMenu implements InventoryHolder {

    public enum Kind {PROXY, SETTINGS}

    public final Kind kind;
    public final Lock lock;
    public final Block block;
    public final Player viewer;
    /** настоящий инвентарь хранилища (для PROXY) */
    public Inventory real;
    public int page = 0;
    public Inventory inv;

    public LockMenu(Kind kind, Lock lock, Block block, Player viewer) {
        this.kind = kind;
        this.lock = lock;
        this.block = block;
        this.viewer = viewer;
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }
}
