package ru.vanilika.lock;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

public class GuiListener implements Listener {

    private final VanilikaLock plugin;
    private final LockGui gui;

    public GuiListener(VanilikaLock plugin) {
        this.plugin = plugin;
        this.gui = plugin.gui();
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof LockMenu m)) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;

        if (m.kind == LockMenu.Kind.SETTINGS) {
            e.setCancelled(true);
            if (e.getClickedInventory() == top) gui.settingsClick(p, m, e.getRawSlot());
            return;
        }

        // зеркало хранилища
        if (e.getClickedInventory() == top) {
            int raw = e.getRawSlot();
            if (raw < LockGui.CONTENT_START) {
                e.setCancelled(true);
                gui.controlClick(p, m, raw);
                return;
            }
            if (!gui.validContent(m, raw)) {
                e.setCancelled(true);
                return;
            }
        }
        // всё остальное делает сам Minecraft, а мы переносим результат в настоящее хранилище
        Bukkit.getScheduler().runTask(plugin, () -> gui.sync(m));
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof LockMenu m)) return;
        for (int raw : e.getRawSlots()) {
            if (raw >= top.getSize()) continue;
            if (m.kind == LockMenu.Kind.SETTINGS || raw < LockGui.CONTENT_START || !gui.validContent(m, raw)) {
                e.setCancelled(true);
                return;
            }
        }
        if (m.kind == LockMenu.Kind.PROXY) Bukkit.getScheduler().runTask(plugin, () -> gui.sync(m));
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder(false) instanceof LockMenu m) gui.close(m);
    }
}
