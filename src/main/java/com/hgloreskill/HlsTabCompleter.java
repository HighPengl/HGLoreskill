package com.hgloreskill;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class HlsTabCompleter implements TabCompleter {
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> l = new ArrayList<>();
        if (args.length == 1) {
            addMatch(l, args[0], "reload", "mana");
        } else if (args.length >= 2 && args[0].equalsIgnoreCase("mana")) {
            if (args.length == 2) {
                addMatch(l, args[1], "give", "set", "remove", "setmax");
            } else if (args.length == 3) {
                // 玩家名补全
                l.addAll(getOnlinePlayerNames(args[2]));
            } else if (args.length == 4) {
                // 数量，提示数字
                return Collections.singletonList("<数量>");
            }
        }
        return l;
    }

    private void addMatch(List<String> list, String current, String... values) {
        String lower = current.toLowerCase();
        for (String s : values) {
            if (s.toLowerCase().startsWith(lower)) list.add(s);
        }
    }

    private List<String> getOnlinePlayerNames(String prefix) {
        List<String> names = new ArrayList<>();
        String lower = prefix.toLowerCase();
        for (var p : org.bukkit.Bukkit.getOnlinePlayers()) {
            if (p.getName().toLowerCase().startsWith(lower)) names.add(p.getName());
        }
        return names;
    }
}