package com.hgloreskill;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class HlsCommandExecutor implements CommandExecutor {
    private final Main plugin;

    public HlsCommandExecutor(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        // ---- 权限检查 ----
        if (!sender.hasPermission("hgloreskill.admin")) {
            sender.sendMessage("§c你没有权限使用此指令！");
            return true;
        }
        // ------------------

        if (args.length == 0) {
            sender.sendMessage("§e/hls reload  - 重载配置");
            sender.sendMessage("§e/hls mana <give|set|remove|setmax> ...");
            return true;
        }
        String sub = args[0].toLowerCase();

        if (sub.equals("reload")) {
            plugin.reloadAll();
            sender.sendMessage("§aHgLoreskill 已重载！");
            return true;
        }

        if (sub.equals("mana")) {
            if (args.length < 3) {
                sender.sendMessage("§e用法: /hls mana give <玩家> <数量>");
                sender.sendMessage("§e/hls mana set <玩家> <数量>");
                sender.sendMessage("§e/hls mana remove <玩家> <数量>");
                sender.sendMessage("§e/hls mana setmax <玩家> <最大法力值>");
                return true;
            }
            String action = args[1].toLowerCase();
            Player target = Bukkit.getPlayer(args[2]);
            if (target == null) {
                sender.sendMessage("§c玩家不在线");
                return true;
            }
            if (action.equals("setmax")) {
                if (args.length < 4) {
                    sender.sendMessage("§e用法: /hls mana setmax <玩家> <最大法力值>");
                    return true;
                }
                try {
                    int max = Integer.parseInt(args[3]);
                    plugin.getManaManager().setMaxMana(target.getUniqueId(), max);
                    sender.sendMessage("§a已将 " + target.getName() + " 的最大法力值设为 " + max);
                } catch (NumberFormatException e) {
                    sender.sendMessage("§c数量必须为整数");
                }
                return true;
            }
            // give/set/remove
            if (args.length < 4) {
                sender.sendMessage("§e用法: /hls mana " + action + " <玩家> <数量>");
                return true;
            }
            try {
                int amount = Integer.parseInt(args[3]);
                switch (action) {
                    case "give":
                        plugin.getManaManager().addMana(target.getUniqueId(), amount);
                        sender.sendMessage("§a给予 " + amount + " 法力值");
                        break;
                    case "set":
                        plugin.getManaManager().setMana(target.getUniqueId(), amount);
                        sender.sendMessage("§a法力值设为 " + amount);
                        break;
                    case "remove":
                        plugin.getManaManager().removeMana(target.getUniqueId(), amount);
                        sender.sendMessage("§a减少 " + amount + " 法力值");
                        break;
                    default:
                        sender.sendMessage("§c未知操作: " + action);
                        break;
                }
            } catch (NumberFormatException e) {
                sender.sendMessage("§c数量必须为整数");
            }
            return true;
        }

        sender.sendMessage("§c未知子命令，请使用 /hls reload 或 /hls mana");
        return true;
    }
}