package ru.vanilika.lock;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.NamespacedKey;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Постановка, открытие, поломка и автоматизация (воронки) защищённых хранилищ */
public class LockListener implements Listener {

    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};

    private final VanilikaLock plugin;
    private final LockManager mgr;
    private final LockGui gui;
    private final Map<String, Long> throttle = new HashMap<>();

    public LockListener(VanilikaLock plugin) {
        this.plugin = plugin;
        this.mgr = plugin.locks();
        this.gui = plugin.gui();
    }

    private boolean every(String key, long ms) {
        long now = System.currentTimeMillis();
        Long last = throttle.get(key);
        if (last != null && now - last < ms) return false;
        throttle.put(key, now);
        if (throttle.size() > 2000) throttle.clear();
        return true;
    }

    private void deny(Player p, Lock l) {
        p.sendActionBar(Text.c("&b✦ Хранилище игрока &f" + l.ownerName + " &7— доступ: &e" + l.mode.title));
        if (every("deny:" + p.getUniqueId(), 6000)) {
            plugin.msg(p, "&bЭто хранилище игрока &f" + l.ownerName + "&b. Сейчас доступ: &e" + l.mode.title + "&b.");
            plugin.msg(p, "&7Попросите владельца открыть доступ или добавить вас в друзья.");
            p.playSound(p.getLocation(), "minecraft:block.note_block.bass", 0.6f, 1.2f);
        }
    }

    private void notifyOwner(Player viewer, Lock l, Block b) {
        if (!plugin.getConfig().getBoolean("notify-owner", true)) return;
        Player owner = plugin.getServer().getPlayer(l.owner);
        if (owner == null || owner.equals(viewer)) return;
        if (!every("notify:" + l.owner + viewer.getUniqueId(), 30000)) return;
        plugin.msg(owner, "&eИгрок &f" + viewer.getName() + " &eпытался открыть ваше хранилище (" + b.getX() + ", " + b.getY() + ", " + b.getZ() + ").");
    }

    private void info(Player p, Lock l) {
        plugin.msg(p, "&bВладелец: &f" + l.ownerName + "&b, доступ: &e" + l.mode.title + "&b.");
    }

    // ====================== сундуки участков Spawn ======================

    /** Предмет помечен ключом, который защита должна обходить (сундук участка из /spawreg) */
    private boolean ignoredItem(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return false;
        var pdc = it.getItemMeta().getPersistentDataContainer();
        for (String k : plugin.getConfig().getStringList("ignore-item-keys")) {
            NamespacedKey nk = NamespacedKey.fromString(k.toLowerCase());
            if (nk != null && pdc.has(nk)) return true;
        }
        return false;
    }

    /** Если сундук участка всё же встал, окончательно выводим его из-под защиты */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRegionChestPlaced(BlockPlaceEvent e) {
        if (ignoredItem(e.getItemInHand())) mgr.addSkip(e.getBlockPlaced());
    }

    // ====================== постановка ======================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Block b = e.getBlockPlaced();
        if (!LockManager.protectable(b.getType())) return;
        Player p = e.getPlayer();
        if (ignoredItem(e.getItemInHand())) return; // сундук участка Spawn не защищаем

        // нельзя пристроить свой сундук к чужому защищённому, чтобы получить к нему доступ
        if (LockManager.partner(b) != null || b.getType().name().endsWith("CHEST")) {
            for (BlockFace f : SIDES) {
                Block n = b.getRelative(f);
                if (n.getType() != b.getType()) continue;
                Lock nl = mgr.lockAt(n);
                if (nl != null && !nl.owner.equals(p.getUniqueId()) && !p.hasPermission("vanilikalock.bypass")) {
                    e.setCancelled(true);
                    plugin.msg(p, "&bРядом стоит защищённый сундук игрока &f" + nl.ownerName + "&b — поставьте свой чуть дальше.");
                    return;
                }
            }
        }

        // старая запись на этом месте уже недействительна
        mgr.removeExact(b);
        if (!p.hasPermission("vanilikalock.use")) return;
        if (!plugin.getConfig().getBoolean("auto-lock", true)) return;
        if (mgr.lockAt(b) != null) return; // второй половиной своего двойного сундука

        int max = plugin.getConfig().getInt("max-locks-per-player", 300);
        if (max > 0 && mgr.countOwned(p.getUniqueId()) >= max) {
            plugin.msg(p, "&bВы достигли лимита защищённых хранилищ: &f" + max + "&b. Это хранилище не защищено.");
            return;
        }
        Mode mode = Mode.from(plugin.getConfig().getString("default-mode", "PRIVATE"));
        mgr.create(p, b, mode);
        if (LockManager.proxySupported(b.getType())) {
            plugin.msg(p, "&a✔ Хранилище защищено: сейчас его открыть можете только вы. Откройте его, чтобы выбрать, кто ещё получит доступ.");
        } else {
            plugin.msg(p, "&a✔ Хранилище защищено. Доступ меняется так: &eShift + ПКМ пустой рукой&a.");
        }
    }

    // ====================== открытие ======================

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null || !LockManager.protectable(b.getType())) return;
        if (mgr.isSkipped(b)) return; // меню участка открывает VanilikaSpawn
        Lock l = mgr.lockAt(b);
        if (l == null) return;

        Player p = e.getPlayer();
        boolean owner = l.owner.equals(p.getUniqueId());
        boolean bypass = p.hasPermission("vanilikalock.bypass");
        boolean main = e.getHand() == EquipmentSlot.HAND;
        boolean sneakInfo = p.isSneaking() && p.getInventory().getItemInMainHand().getType().isAir();

        if (sneakInfo) {
            e.setCancelled(true);
            if (!main) return;
            if (owner || bypass) gui.openSettings(p, b, l);
            else info(p, l);
            return;
        }
        if (owner && LockManager.proxySupported(b.getType())) {
            e.setCancelled(true);
            if (main) gui.openContainer(p, b, l);
            return;
        }
        if (!mgr.canOpen(p, l)) {
            e.setCancelled(true);
            if (main) {
                deny(p, l);
                notifyOwner(p, l, b);
            }
            return;
        }
        if (gui.isOpen(l)) {
            e.setCancelled(true);
            if (main) plugin.msg(p, "&bВладелец сейчас использует это хранилище — подождите немного.");
            return;
        }
        if (!owner && main) {
            l.record("&8" + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + " &f" + p.getName());
        }
    }

    // ====================== поломка и взрывы ======================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (!LockManager.protectable(b.getType())) return;
        if (mgr.isSkipped(b)) {
            mgr.removeSkip(b);
            return;
        }
        Lock l = mgr.lockAt(b);
        if (l == null) return;
        Player p = e.getPlayer();
        if (gui.isOpen(l)) {
            e.setCancelled(true);
            plugin.msg(p, "&bХранилище сейчас открыто — закройте его, чтобы сломать.");
            return;
        }
        if (l.owner.equals(p.getUniqueId()) || p.hasPermission("vanilikalock.bypass")) {
            mgr.onBlockRemoved(b);
            if (!l.owner.equals(p.getUniqueId())) plugin.msg(p, "&7Защита хранилища игрока " + l.ownerName + " снята.");
            return;
        }
        e.setCancelled(true);
        deny(p, l);
        notifyOwner(p, l, b);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        if (!plugin.getConfig().getBoolean("protect-from-explosions", true)) return;
        e.blockList().removeIf(b -> LockManager.protectable(b.getType()) && mgr.lockAt(b) != null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        if (!plugin.getConfig().getBoolean("protect-from-explosions", true)) return;
        e.blockList().removeIf(b -> LockManager.protectable(b.getType()) && mgr.lockAt(b) != null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMobGrief(EntityChangeBlockEvent e) {
        if (e.getEntity() instanceof Player) return;
        Block b = e.getBlock();
        if (LockManager.protectable(b.getType()) && mgr.lockAt(b) != null) e.setCancelled(true);
    }

    // ====================== воронки и автоматика ======================

    private Block blockOf(Inventory inv) {
        InventoryHolder h = inv.getHolder(false);
        if (h instanceof DoubleChest dc) h = dc.getLeftSide(false);
        if (h instanceof BlockState bs) return bs.getBlock();
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHopper(InventoryMoveItemEvent e) {
        Block from = blockOf(e.getSource());
        Block to = blockOf(e.getDestination());
        if (from == null && to == null) return;

        Lock fl = from != null && LockManager.protectable(from.getType()) ? mgr.lockAt(from) : null;
        Lock tl = to != null && LockManager.protectable(to.getType()) ? mgr.lockAt(to) : null;

        // пока владелец работает с хранилищем через меню — автоматика его не трогает
        if ((fl != null && gui.isOpen(fl)) || (tl != null && gui.isOpen(tl))) {
            e.setCancelled(true);
            return;
        }
        // воронка чужого владельца не должна вытягивать вещи из закрытого хранилища
        if (fl != null && fl.mode != Mode.PUBLIC) {
            if (tl == null || !mgr.sameOwnerOrTrusted(fl.owner, tl.owner)) e.setCancelled(true);
        }
    }
}
