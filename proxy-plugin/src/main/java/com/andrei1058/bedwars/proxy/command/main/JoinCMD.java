package com.andrei1058.bedwars.proxy.command.main;

import com.andrei1058.bedwars.proxy.arenamanager.ArenaManager;
import com.andrei1058.bedwars.proxy.api.ArenaStatus;
import com.andrei1058.bedwars.proxy.api.CachedArena;
import com.andrei1058.bedwars.proxy.command.SubCommand;
import com.andrei1058.bedwars.proxy.api.Messages;
import com.andrei1058.bedwars.proxy.language.Language;
import com.andrei1058.bedwars.proxy.language.LanguageManager;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.andrei1058.bedwars.proxy.BedWarsProxy.getParty;
import static com.andrei1058.bedwars.proxy.language.Language.getMsg;

public class JoinCMD extends SubCommand {

    public JoinCMD(String name, String permission) {
        super(name, permission);
    }

    @Override
    public void execute(CommandSender s, String[] args) {
        if (!(s instanceof Player)) return;
        Player p = (Player) s;
        if (!p.hasPermission("bw.join")) {
            p.sendMessage(Language.getMsg(p, Messages.COMMAND_NOT_FOUND_OR_INSUFF_PERMS));
            return;
        }
        if (args.length < 1 || args.length > 2) {
            s.sendMessage(getMsg(p, Messages.COMMAND_JOIN_USAGE));
            return;
        }
        // Keep the single-argument routes unchanged; two arguments always mean group + arena.
        if (args.length == 1 && args[0].equalsIgnoreCase("random")) {
            if (!ArenaManager.getInstance().joinRandomArena(p)) {
                s.sendMessage(getMsg(p, Messages.COMMAND_JOIN_NO_EMPTY_FOUND));
            }
            return;
        }
        if (args.length == 1 && ArenaManager.hasGroup(args[0])) {
            ArenaManager.getInstance().joinRandomFromGroup(p, args[0]);
            return;
        }
        if (getParty().hasParty(p.getUniqueId()) && !getParty().isOwner(p.getUniqueId())) {
            p.sendMessage(getMsg(p, Messages.COMMAND_JOIN_DENIED_NOT_PARTY_LEADER));
            return;
        }
        String group = args.length == 2 ? args[0] : null;
        String name = args[args.length - 1];
        List<CachedArena> arenas = findArenas(ArenaManager.getArenas(), group, name,
                LanguageManager.get().getPlayerLanguage(p));
        arenas.sort(ArenaManager.getComparator());
        if (!arenas.isEmpty()) {
            // addPlayer retains party-size, VIP/full-arena and event checks.
            arenas.get(0).addPlayer(p, null);
            return;
        }
        s.sendMessage(getMsg(p, Messages.COMMAND_JOIN_GROUP_OR_ARENA_NOT_FOUND)
                .replace("{name}", String.join(" ", args)));
    }

    static List<CachedArena> findArenas(List<CachedArena> source, String group, String name,
                                       com.andrei1058.bedwars.proxy.api.Language language) {
        List<CachedArena> exact = new ArrayList<>();
        List<CachedArena> partial = new ArrayList<>();
        for (CachedArena arena : source) {
            if (group != null && !arena.getArenaGroup().equalsIgnoreCase(group)) continue;
            if (arena.getStatus() != ArenaStatus.WAITING && arena.getStatus() != ArenaStatus.STARTING) continue;
            String rawName = arena.getArenaName();
            String displayName = displayName(arena, language);
            if (rawName.equalsIgnoreCase(name) || displayName.equalsIgnoreCase(name)) {
                exact.add(arena);
            } else if (rawName.contains(name) || displayName.contains(name)) {
                // Preserve the legacy case-sensitive substring match as a fallback only.
                partial.add(arena);
            }
        }
        return exact.isEmpty() ? partial : exact;
    }

    private static String displayName(CachedArena arena, com.andrei1058.bedwars.proxy.api.Language language) {
        // arena_name is supplied by the backend, not the remote instance identifier.
        // A localized display name may expose the map name (e.g. Invasion).
        String display = language == null ? null : arena.getDisplayName(language);
        return display == null ? "" : ChatColor.stripColor(display);
    }

    @Override
    public List<String> tabComplete(CommandSender s, String alias, String[] args, Location location) {
        List<String> tab = new ArrayList<>();
        if (!(s instanceof Player) || !s.hasPermission("bw.join")) return tab;
        // ParentCommand passes the full arguments, including "join".
        if (args.length != 2 && args.length != 3) return tab;
        com.andrei1058.bedwars.proxy.api.Language language = LanguageManager.get().getPlayerLanguage((Player) s);
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 2) addCompletion(tab, "random", prefix);
        for (CachedArena arena : ArenaManager.getArenas()) {
            if (args.length == 3 && !arena.getArenaGroup().equalsIgnoreCase(args[1])) continue;
            if (args.length == 2) addCompletion(tab, arena.getArenaGroup(), prefix);
            addCompletion(tab, arena.getArenaName(), prefix);
            addCompletion(tab, displayName(arena, language), prefix);
        }
        return tab;
    }

    private static void addCompletion(List<String> tab, String value, String prefix) {
        if (!value.isEmpty() && value.toLowerCase(Locale.ROOT).startsWith(prefix)
                && tab.stream().noneMatch(existing -> existing.equalsIgnoreCase(value))) {
            tab.add(value);
        }
    }
}
