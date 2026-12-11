package ru.vanilika.lock;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Text {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final MiniMessage MM = MiniMessage.miniMessage();
    public static final TextColor LILAC = TextColor.color(0xC9A7EB);

    private Text() {
    }

    /** Обычный текст с цветами через & */
    public static Component c(String legacy) {
        return LEGACY.deserialize(legacy);
    }

    /** Для предметов: без курсива */
    public static Component i(String legacy) {
        return LEGACY.deserialize(legacy).decoration(TextDecoration.ITALIC, false);
    }

    public static List<Component> lore(String... lines) {
        List<Component> out = new ArrayList<>();
        for (String l : lines) out.add(i(l));
        return out;
    }

    public static Component brand() {
        return MM.deserialize("<gradient:#C9A7EB:#FF9BD2><bold>Vanilika Lock</bold></gradient>");
    }

    /** Заголовок окна: ✦ Vanilika Lock ✦ */
    public static Component title() {
        return Component.text("✦ ", LILAC).append(brand()).append(Component.text(" ✦", LILAC));
    }

    public static Component title(String suffix) {
        return Component.text("✦ ", LILAC).append(brand())
                .append(Component.text(" · " + suffix, LILAC));
    }

    public static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    public static String percent(double chance) {
        return String.format(Locale.US, "%.2f%%", chance * 100.0);
    }
}
