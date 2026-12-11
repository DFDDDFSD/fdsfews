package ru.vanilika.lock;

import org.bukkit.Material;

/** Кто может открыть хранилище */
public enum Mode {
    PRIVATE("ТОЛЬКО Я", Material.IRON_DOOR, "&6", "Открыть сможете только вы и ваши друзья", "Сейчас: только вы"),
    SETTLEMENT("ПОСЕЛЕНИЕ", Material.CHERRY_SAPLING, "&d", "Откроете вы, друзья и участники вашего поселения", "Сейчас: участники поселения"),
    PUBLIC("ВСЕ ИГРОКИ", Material.OAK_DOOR, "&a", "Открыть сможет любой игрок на сервере", "Сейчас: все игроки");

    public final String title;
    public final Material icon;
    public final String color;
    public final String description;
    public final String status;

    Mode(String title, Material icon, String color, String description, String status) {
        this.title = title;
        this.icon = icon;
        this.color = color;
        this.description = description;
        this.status = status;
    }

    public static Mode from(String s) {
        if (s == null) return PRIVATE;
        try {
            return valueOf(s.toUpperCase());
        } catch (IllegalArgumentException e) {
            return PRIVATE;
        }
    }
}
