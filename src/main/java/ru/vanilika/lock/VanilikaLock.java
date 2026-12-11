package ru.vanilika.lock;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/** Vanilika Lock: приват сундуков, бочек, шалкеров и других хранилищ */
public class VanilikaLock extends JavaPlugin {

    public static final String PREFIX = "&b✦ &fVanilika Lock &8» &r";

    private LockManager locks;
    private LockGui gui;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        locks = new LockManager(this);
        locks.load();
        gui = new LockGui(this);

        getServer().getPluginManager().registerEvents(new LockListener(this), this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);

        LockCommand cmd = new LockCommand(this);
        var pc = getCommand("lock");
        if (pc != null) {
            pc.setExecutor(cmd);
            pc.setTabCompleter(cmd);
        }
        Bukkit.getScheduler().runTaskTimer(this, () -> locks.save(), 6000L, 6000L);
        getLogger().info("Vanilika Lock: защищённых хранилищ: " + locks.all().size());
    }

    @Override
    public void onDisable() {
        if (gui != null) gui.syncAll();
        if (locks != null) locks.save();
    }

    public LockManager locks() {
        return locks;
    }

    public LockGui gui() {
        return gui;
    }

    public void msg(CommandSender to, String text) {
        to.sendMessage(Text.c(PREFIX + text));
    }
}
