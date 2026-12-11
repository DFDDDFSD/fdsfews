package ru.vanilika.lock;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class LockCommand implements TabExecutor {

    private final VanilikaLock plugin;

    public LockCommand(VanilikaLock plugin) {
        this.plugin = plugin;
    }

    private void help(CommandSender s, String label) {
        plugin.msg(s, "&fКак пользоваться:");
        plugin.msg(s, "&7Поставьте сундук — он сразу защищён. &fОткройте его &7и выберите кнопкой сверху, кто сможет открыть.");
        plugin.msg(s, "&e/" + label + " trust <ник> &7— друг, открывает все ваши хранилища");
        plugin.msg(s, "&e/" + label + " untrust <ник> &7— убрать друга");
        plugin.msg(s, "&e/" + label + " list &7— список друзей");
        plugin.msg(s, "&e/" + label + " info &7— владелец и доступ у хранилища, на которое вы смотрите");
        plugin.msg(s, "&e/" + label + " mode <private|settlement|public> &7— режим этого хранилища");
        plugin.msg(s, "&e/" + label + " remove &7— снять защиту");
        plugin.msg(s, "&7Печи, воронки и т.п.: &eShift + ПКМ пустой рукой &7— меню доступа.");
    }

    private Block target(Player p) {
        Block t = p.getTargetBlockExact(6);
        if (t == null || !LockManager.protectable(t.getType())) {
            plugin.msg(p, "&bПосмотрите на сундук, бочку или другое хранилище (до 6 блоков).");
            return null;
        }
        return t;
    }

    private UUID resolve(Player p, String name) {
        OfflinePlayer op = Bukkit.getOfflinePlayer(name);
        if (!op.isOnline() && !op.hasPlayedBefore()) {
            plugin.msg(p, "&bИгрок &f" + name + " &bне найден (он должен хотя бы раз зайти на сервер).");
            return null;
        }
        return op.getUniqueId();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            plugin.msg(sender, "&bТолько для игроков.");
            return true;
        }
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        LockManager mgr = plugin.locks();
        switch (sub) {
            case "trust" -> {
                if (args.length < 2) {
                    plugin.msg(p, "&bИспользование: /" + label + " trust <ник>");
                    return true;
                }
                UUID id = resolve(p, args[1]);
                if (id == null) return true;
                if (id.equals(p.getUniqueId())) {
                    plugin.msg(p, "&bСебя добавлять не нужно.");
                    return true;
                }
                mgr.trusted(p.getUniqueId()).add(id);
                mgr.save();
                plugin.msg(p, "&a✔ &f" + args[1] + " &aтеперь друг: может открывать все ваши защищённые хранилища.");
            }
            case "untrust" -> {
                if (args.length < 2) {
                    plugin.msg(p, "&bИспользование: /" + label + " untrust <ник>");
                    return true;
                }
                UUID id = resolve(p, args[1]);
                if (id == null) return true;
                mgr.trusted(p.getUniqueId()).remove(id);
                mgr.save();
                plugin.msg(p, "&7Игрок &f" + args[1] + " &7больше не друг.");
            }
            case "list" -> {
                List<String> names = new ArrayList<>();
                for (UUID id : mgr.trusted(p.getUniqueId())) {
                    String n = Bukkit.getOfflinePlayer(id).getName();
                    names.add(n == null ? id.toString() : n);
                }
                plugin.msg(p, "&bДрузья: &f" + (names.isEmpty() ? "пока никого" : String.join(", ", names)));
            }
            case "info" -> {
                Block t = target(p);
                if (t == null) return true;
                Lock l = mgr.lockAt(t);
                if (l == null) plugin.msg(p, "&7Это хранилище не защищено.");
                else plugin.msg(p, "&bВладелец: &f" + l.ownerName + "&b, доступ: " + l.mode.color + l.mode.title + "&b.");
            }
            case "mode" -> {
                Block t = target(p);
                if (t == null) return true;
                Lock l = mgr.lockAt(t);
                if (l == null) {
                    plugin.msg(p, "&7Это хранилище не защищено.");
                    return true;
                }
                if (!l.owner.equals(p.getUniqueId()) && !p.hasPermission("vanilikalock.admin")) {
                    plugin.msg(p, "&bРежим меняет только владелец.");
                    return true;
                }
                if (args.length < 2) {
                    plugin.msg(p, "&bИспользование: /" + label + " mode <private|settlement|public>");
                    return true;
                }
                Mode m = switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "private", "me" -> Mode.PRIVATE;
                    case "settlement", "town" -> Mode.SETTLEMENT;
                    case "public", "all" -> Mode.PUBLIC;
                    default -> null;
                };
                if (m == null) {
                    plugin.msg(p, "&bРежимы: private, settlement, public.");
                    return true;
                }
                l.mode = m;
                mgr.save();
                plugin.msg(p, "&a✔ Теперь хранилище: " + m.color + m.title);
            }
            case "remove" -> {
                Block t = target(p);
                if (t == null) return true;
                Lock l = mgr.lockAt(t);
                if (l == null) {
                    plugin.msg(p, "&7Это хранилище и так не защищено.");
                    return true;
                }
                if (!l.owner.equals(p.getUniqueId()) && !p.hasPermission("vanilikalock.admin")) {
                    plugin.msg(p, "&bСнять защиту может только владелец.");
                    return true;
                }
                mgr.removeAt(t);
                plugin.msg(p, "&7Защита снята: хранилище теперь открыто для всех.");
            }
            case "claim" -> {
                if (!p.hasPermission("vanilikalock.admin")) {
                    plugin.msg(p, "&bНет прав.");
                    return true;
                }
                Block t = target(p);
                if (t == null) return true;
                if (mgr.lockAt(t) != null) {
                    plugin.msg(p, "&bЭто хранилище уже защищено.");
                    return true;
                }
                UUID owner = p.getUniqueId();
                String ownerName = p.getName();
                if (args.length > 1) {
                    owner = resolve(p, args[1]);
                    if (owner == null) return true;
                    ownerName = args[1];
                }
                mgr.createFor(owner, ownerName, t, Mode.from(plugin.getConfig().getString("default-mode", "PRIVATE")));
                plugin.msg(p, "&a✔ Хранилище закреплено за игроком &f" + ownerName + "&a.");
            }
            default -> help(p, label);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("trust", "untrust", "list", "info", "mode", "remove", "claim", "help")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(s);
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("trust") || args[0].equalsIgnoreCase("untrust") || args[0].equalsIgnoreCase("claim"))) {
            for (Player pl : Bukkit.getOnlinePlayers()) out.add(pl.getName());
        } else if (args.length == 2 && args[0].equalsIgnoreCase("mode")) {
            out.addAll(List.of("private", "settlement", "public"));
        }
        return out;
    }
}
