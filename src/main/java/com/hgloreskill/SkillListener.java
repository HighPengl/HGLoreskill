package com.hgloreskill;

import io.lumine.mythic.bukkit.MythicBukkit;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class SkillListener implements Listener {
    private final Main plugin;
    private final ManaManager manaManager;
    private final Random random = new Random();

    public SkillListener(Main plugin, ManaManager manaManager) {
        this.plugin = plugin;
        this.manaManager = manaManager;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Action action = event.getAction();
        if (action == Action.PHYSICAL) return;

        // 避免主手和副手重复触发（按需决定是否保留）
        if (event.getHand() != EquipmentSlot.HAND) return;

        for (SkillConfig config : plugin.getSkillConfigs()) {
            String ac = config.getAction();
            if (!ac.equals("RIGHT_CLICK") && !ac.equals("LEFT_CLICK") &&
                    !ac.equals("SHIFT_RIGHT_CLICK") && !ac.equals("SHIFT_LEFT_CLICK")) continue;

            if (!matchesInteraction(action, ac, player)) continue;

            ItemStack item = getItem(player, config.getEquipmentSlot());
            if (item == null || !hasLore(item, config.getLore())) continue;

            if (!applyChecks(player, config)) return;

            executeSkill(player, config);
            event.setCancelled(true);
            return;
        }
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!(event instanceof EntityDamageByEntityEvent)) return;

        for (SkillConfig config : plugin.getSkillConfigs()) {
            if (!config.getAction().equals("DAMAGE")) continue;

            ItemStack item = getItem(player, config.getEquipmentSlot());
            if (item == null || !hasLore(item, config.getLore())) continue;

            if (!applyChecks(player, config)) return;
            executeSkill(player, config);
            return;
        }
    }

    @EventHandler
    public void onPlayerAttack(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;

        for (SkillConfig config : plugin.getSkillConfigs()) {
            if (!config.getAction().equals("ATTACK")) continue;

            ItemStack item = getItem(player, config.getEquipmentSlot());
            if (item == null || !hasLore(item, config.getLore())) continue;

            if (!applyChecks(player, config)) return;
            executeSkill(player, config);
            return;
        }
    }

    private boolean applyChecks(Player player, SkillConfig config) {
        // 权限
        if (!config.getPermission().isEmpty() && !player.hasPermission(config.getPermission())) {
            sendMsg(player, config.getMessage("no-permission"));
            return false;
        }
        // 变量检测
        if (!config.getVariable().isEmpty()) {
            String valueStr = PlaceholderAPI.setPlaceholders(player, config.getVariable());
            try {
                double current = Double.parseDouble(valueStr);
                if (current < config.getVariableMin()) {
                    String msg = config.getMessage("variable-fail")
                            .replace("{required}", String.valueOf(config.getVariableMin()))
                            .replace("{current}", valueStr);
                    sendMsg(player, msg);
                    return false;
                }
            } catch (NumberFormatException ignored) {}
        }
        // 冷却组
        long remaining = plugin.getCooldownManager().getRemaining(player.getUniqueId(), config.getGroup());
        if (remaining > 0) {
            String msg = config.getMessage("cooldown").replace("{time}", String.valueOf(remaining));
            sendMsg(player, msg);
            return false;
        }
        // 几率检测
        if (config.getChance() < 100) {
            int roll = random.nextInt(100) + 1;
            if (roll > config.getChance()) {
                sendMsg(player, config.getChanceFailMessage());   // 几率失败提示
                return false;
            }
        }
        // 法力值检测
        int manaCost = config.getManaCost();
        if (manaCost > 0) {
            int currentMana = manaManager.getMana(player.getUniqueId());
            if (currentMana < manaCost) {
                String msg = config.getMessage("mana-fail")
                        .replace("{required}", String.valueOf(manaCost))
                        .replace("{current}", String.valueOf(currentMana));
                sendMsg(player, msg);
                return false;
            }
        }
        return true;
    }

    private void executeSkill(Player player, SkillConfig config) {
        if (config.getManaCost() > 0) {
            manaManager.removeMana(player.getUniqueId(), config.getManaCost());
        }
        if (!config.getGroup().isEmpty()) {
            plugin.getCooldownManager().setCooldown(player.getUniqueId(), config.getGroup(), config.getCooldown());
        }
        try {
            MythicBukkit.inst().getAPIHelper().castSkill(player, config.getCastSkill());
        } catch (Exception e) {
            plugin.getLogger().severe("无法释放技能 " + config.getCastSkill() + ": " + e.getMessage());
        }
        sendMsg(player, config.getMessage("cast"));
    }

    private boolean matchesInteraction(Action action, String configAction, Player player) {
        return switch (configAction) {
            case "RIGHT_CLICK" -> action.isRightClick();
            case "LEFT_CLICK" -> action.isLeftClick();
            case "SHIFT_RIGHT_CLICK" -> action.isRightClick() && player.isSneaking();
            case "SHIFT_LEFT_CLICK" -> action.isLeftClick() && player.isSneaking();
            default -> false;
        };
    }

    private ItemStack getItem(Player player, String slotStr) {
        return switch (slotStr) {
            case "HAND", "MAIN_HAND" -> player.getInventory().getItemInMainHand();
            case "OFF_HAND" -> player.getInventory().getItemInOffHand();
            case "HEAD", "HELMET" -> player.getInventory().getHelmet();
            case "CHEST", "CHESTPLATE" -> player.getInventory().getChestplate();
            case "LEGS", "LEGGINGS" -> player.getInventory().getLeggings();
            case "FEET", "BOOTS" -> player.getInventory().getBoots();
            default -> player.getInventory().getItemInMainHand();
        };
    }

    private boolean hasLore(ItemStack item, String keyword) {
        if (!item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta.hasLore()) {
            for (String line : meta.getLore()) {
                if (line.contains(keyword)) return true;
            }
        }
        return false;
    }

    private void sendMsg(Player player, String msg) {
        if (msg != null && !msg.isEmpty()) {
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', msg));
        }
    }
}