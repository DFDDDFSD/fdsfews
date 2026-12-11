package ru.vanilika.lock;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Меню хранилища с кнопками режима сверху.
 * Для сундуков, бочек и шалкеров владельцу открывается «зеркало» хранилища: верхний ряд — кнопки,
 * ниже — настоящие слоты. Все изменения сразу переносятся в настоящее хранилище.
 */
public class LockGui {

    // верхний ряд зеркала
    public static final int C_PREV = 0, C_OWNER = 1, C_PRIVATE = 3, C_SETTLEMENT = 4, C_PUBLIC = 5, C_LOG = 6, C_TIP = 7, C_NEXT = 8;
    public static final int CONTENT_START = 9, PER_PAGE = 45;
    // меню настроек (27 слотов)
    private static final int S_INFO = 4, S_PRIVATE = 11, S_SETTLEMENT = 13, S_PUBLIC = 15, S_CLOSE = 22;

    private final VanilikaLock plugin;
    /** ключ защиты -> открытое зеркало */
    private final Map<String, LockMenu> open = new HashMap<>();

    public LockGui(VanilikaLock plugin) {
        this.plugin = plugin;
    }

    // ====================== помощники ======================

    private ItemStack pane(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Component.space());
        it.setItemMeta(meta);
        return it;
    }

    private ItemStack item(Material m, String name, List<Component> lore, boolean glow) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Text.i(name));
        if (lore != null && !lore.isEmpty()) meta.lore(lore);
        if (glow) meta.setEnchantmentGlintOverride(true);
        it.setItemMeta(meta);
        return it;
    }

    public boolean isOpen(Lock l) {
        return open.containsKey(l.key());
    }

    public Collection<LockMenu> openMenus() {
        return open.values();
    }

    private ItemStack modeButton(Mode mode, Lock lock) {
        boolean selected = lock.mode == mode;
        List<Component> lore = new ArrayList<>();
        lore.add(Text.i("&7" + mode.description));
        lore.add(Text.i(""));
        if (selected) {
            lore.add(Text.i("&a✔ Сейчас выбрано"));
        } else {
            lore.add(Text.i("&eНажмите, чтобы выбрать"));
        }
        if (mode == Mode.SETTLEMENT) {
            String sn = plugin.locks().settlementOf(lock.owner);
            lore.add(Text.i(sn == null ? "&8Вы пока не состоите в поселении" : "&7Ваше поселение: &d" + sn));
        }
        return item(mode.icon, mode.color + "&l" + mode.title, lore, selected);
    }

    private ItemStack ownerHead(Lock lock) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) it.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(lock.owner));
        meta.displayName(Text.i("&f&lВладелец: &b" + lock.ownerName));
        int friends = plugin.locks().trusted(lock.owner).size();
        String sn = plugin.locks().settlementOf(lock.owner);
        meta.lore(Text.lore(
                "&7" + lock.mode.status,
                "&7Друзей (открывают всегда): &f" + friends,
                "&7Поселение: &f" + (sn == null ? "нет" : sn),
                "",
                "&8Добавить друга: /lock trust <ник>"));
        it.setItemMeta(meta);
        return it;
    }

    /** Кто открывал этот сундук (последние 8 раз, без владельца) */
    private ItemStack journal(Lock lock) {
        List<Component> lore = new ArrayList<>();
        if (lock.log.isEmpty()) {
            lore.add(Text.i("&7Пока никто, кроме вас, не открывал."));
        } else {
            lore.add(Text.i("&7Последние открытия:"));
            for (String line : lock.log) lore.add(Text.i(line));
        }
        lore.add(Text.i(""));
        lore.add(Text.i("&8Журнал очищается при перезапуске"));
        return item(Material.WRITABLE_BOOK, "&b&lЖУРНАЛ ДОСТУПА", lore, false);
    }

    private ItemStack tip() {
        return item(Material.BOOK, "&e&lКАК ЭТО РАБОТАЕТ", Text.lore(
                "&7Выберите кнопкой, кто сможет",
                "&7открыть &fименно этот &7сундук:",
                "&6• Только я &7— вы и друзья",
                "&d• Поселение &7— участники вашего поселения",
                "&a• Все игроки &7— любой желающий",
                "",
                "&8Настройка у каждого сундука своя"), false);
    }

    // ====================== зеркало хранилища ======================

    /** Открывает владельцу зеркало хранилища с кнопками сверху. Возвращает false, если нельзя. */
    public boolean openContainer(Player p, org.bukkit.block.Block b, Lock lock) {
        BlockState st = b.getState();
        if (!(st instanceof Container c)) return false;
        Inventory real = c.getInventory();
        if (isOpen(lock)) {
            plugin.msg(p, "&bСундук уже открыт — подождите немного.");
            return false;
        }
        if (!real.getViewers().isEmpty()) {
            plugin.msg(p, "&bСундук сейчас открыт другим игроком — подождите немного.");
            return false;
        }
        LockMenu m = new LockMenu(LockMenu.Kind.PROXY, lock, b, p);
        m.real = real;
        m.inv = Bukkit.createInventory(m, 54, Text.title("Хранилище · " + lock.ownerName));
        render(m);
        open.put(lock.key(), m);
        p.openInventory(m.inv);
        p.playSound(b.getLocation(), "minecraft:block.chest.open", 0.8f, 1.0f);
        return true;
    }

    private int pages(LockMenu m) {
        return Math.max(1, (m.real.getSize() + PER_PAGE - 1) / PER_PAGE);
    }

    public void render(LockMenu m) {
        Inventory inv = m.inv;
        ItemStack bg = pane(Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        for (int i = 0; i < 9; i++) inv.setItem(i, bg);
        inv.setItem(C_OWNER, ownerHead(m.lock));
        inv.setItem(C_PRIVATE, modeButton(Mode.PRIVATE, m.lock));
        inv.setItem(C_SETTLEMENT, modeButton(Mode.SETTLEMENT, m.lock));
        inv.setItem(C_PUBLIC, modeButton(Mode.PUBLIC, m.lock));
        inv.setItem(C_LOG, journal(m.lock));
        inv.setItem(C_TIP, tip());
        int pages = pages(m);
        if (pages > 1) {
            inv.setItem(C_PREV, item(Material.SPECTRAL_ARROW, "&e&l← Страница " + (m.page == 0 ? pages : m.page),
                    Text.lore("&7Страница &f" + (m.page + 1) + "&7/&f" + pages), false));
            inv.setItem(C_NEXT, item(Material.SPECTRAL_ARROW, "&e&lСтраница " + (m.page + 2 > pages ? 1 : m.page + 2) + " →",
                    Text.lore("&7Страница &f" + (m.page + 1) + "&7/&f" + pages), false));
        }
        ItemStack filler = pane(Material.GRAY_STAINED_GLASS_PANE);
        for (int s = CONTENT_START; s < 54; s++) {
            int idx = m.page * PER_PAGE + (s - CONTENT_START);
            inv.setItem(s, idx < m.real.getSize() ? m.real.getItem(idx) : filler);
        }
    }

    /** Содержимое зеркала -> настоящее хранилище */
    public void sync(LockMenu m) {
        for (int s = CONTENT_START; s < 54; s++) {
            int idx = m.page * PER_PAGE + (s - CONTENT_START);
            if (idx < m.real.getSize()) m.real.setItem(idx, m.inv.getItem(s));
        }
    }

    public boolean validContent(LockMenu m, int rawSlot) {
        if (rawSlot < CONTENT_START || rawSlot >= 54) return false;
        return m.page * PER_PAGE + (rawSlot - CONTENT_START) < m.real.getSize();
    }

    public void controlClick(Player p, LockMenu m, int slot) {
        if (slot == C_PRIVATE) setMode(p, m, Mode.PRIVATE);
        else if (slot == C_SETTLEMENT) setMode(p, m, Mode.SETTLEMENT);
        else if (slot == C_PUBLIC) setMode(p, m, Mode.PUBLIC);
        else if ((slot == C_PREV || slot == C_NEXT) && pages(m) > 1) {
            sync(m);
            int pages = pages(m);
            m.page = slot == C_NEXT ? (m.page + 1) % pages : (m.page + pages - 1) % pages;
            render(m);
            p.playSound(p.getLocation(), "minecraft:ui.button.click", 0.6f, 1.2f);
        }
    }

    private void setMode(Player p, LockMenu m, Mode mode) {
        if (m.lock.mode == mode) return;
        m.lock.mode = mode;
        plugin.locks().save();
        render(m);
        p.playSound(p.getLocation(), "minecraft:block.note_block.chime", 0.8f, 1.3f);
        p.sendActionBar(Text.c("&b✦ Теперь этот сундук: " + mode.color + "&l" + mode.title + " &7— " + mode.description.toLowerCase()));
        if (mode == Mode.SETTLEMENT && !plugin.locks().inAnySettlement(m.lock.owner)) {
            plugin.msg(p, "&bВы пока не состоите в поселении, поэтому сейчас сундук откроете только вы и друзья.");
        }
    }

    public void close(LockMenu m) {
        if (m.kind == LockMenu.Kind.PROXY) {
            sync(m);
            open.remove(m.lock.key());
            m.viewer.playSound(m.block.getLocation(), "minecraft:block.chest.close", 0.8f, 1.0f);
        }
    }

    /** Остановка плагина: сохранить всё из открытых зеркал */
    public void syncAll() {
        for (LockMenu m : new ArrayList<>(open.values())) sync(m);
    }

    // ====================== меню настроек (для печей, воронок и т.п.) ======================

    public void openSettings(Player p, org.bukkit.block.Block b, Lock lock) {
        LockMenu m = new LockMenu(LockMenu.Kind.SETTINGS, lock, b, p);
        m.inv = Bukkit.createInventory(m, 27, Text.title("Доступ к хранилищу"));
        renderSettings(m);
        p.openInventory(m.inv);
    }

    private void renderSettings(LockMenu m) {
        Inventory inv = m.inv;
        ItemStack bg = pane(Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        for (int i = 0; i < 27; i++) inv.setItem(i, bg);
        inv.setItem(S_INFO, ownerHead(m.lock));
        inv.setItem(S_PRIVATE, modeButton(Mode.PRIVATE, m.lock));
        inv.setItem(S_SETTLEMENT, modeButton(Mode.SETTLEMENT, m.lock));
        inv.setItem(S_PUBLIC, modeButton(Mode.PUBLIC, m.lock));
        inv.setItem(S_CLOSE, item(Material.BARRIER, "&b&lЗАКРЫТЬ", null, false));
    }

    public void settingsClick(Player p, LockMenu m, int slot) {
        Mode mode = slot == S_PRIVATE ? Mode.PRIVATE : slot == S_SETTLEMENT ? Mode.SETTLEMENT : slot == S_PUBLIC ? Mode.PUBLIC : null;
        if (slot == S_CLOSE) {
            p.closeInventory();
            return;
        }
        if (mode == null || m.lock.mode == mode) return;
        m.lock.mode = mode;
        plugin.locks().save();
        renderSettings(m);
        p.playSound(p.getLocation(), "minecraft:block.note_block.chime", 0.8f, 1.3f);
        p.sendActionBar(Text.c("&b✦ Теперь это хранилище: " + mode.color + "&l" + mode.title));
    }
}
