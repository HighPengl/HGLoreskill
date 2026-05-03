package com.hgloreskill;

import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.Map;

public class SkillConfig {
    private final String key;
    private final String lore;
    private final String action;       // RIGHT_CLICK, LEFT_CLICK, SHIFT_RIGHT_CLICK, SHIFT_LEFT_CLICK, DAMAGE, ATTACK
    private final int chance;          // 1-100
    private final String equipmentSlot;
    private final int cooldown;
    private final String group;
    private final String permission;
    private final String variable;
    private final double variableMin;
    private final int manaCost;
    private final String castSkill;
    private final Map<String, String> messages;

    public SkillConfig(String key, String lore, String action, int chance, String equipmentSlot,
                       int cooldown, String group, String permission, String variable,
                       double variableMin, int manaCost, String castSkill,
                       Map<String, String> messages) {
        this.key = key;
        this.lore = lore;
        this.action = action;
        this.chance = chance;
        this.equipmentSlot = equipmentSlot;
        this.cooldown = cooldown;
        this.group = group;
        this.permission = permission;
        this.variable = variable;
        this.variableMin = variableMin;
        this.manaCost = manaCost;
        this.castSkill = castSkill;
        this.messages = messages;
    }

    public static SkillConfig loadFromConfig(String key, ConfigurationSection section) {
        String lore = section.getString("lore", "");
        String action = section.getString("action", "RIGHT_CLICK").toUpperCase();
        int chance = section.getInt("chance", 100);
        String equipmentSlot = section.getString("equipment-slot", "HAND").toUpperCase();
        int cooldown = section.getInt("cooldown", 0);
        String group = section.getString("group", "");
        String permission = section.getString("permission", "");
        String variable = section.getString("variable", "");
        double variableMin = section.getDouble("variable-min", 0);
        int manaCost = section.getInt("mana-cost", 0);
        String castSkill = section.getString("cast-skill", "");

        Map<String, String> messages = new HashMap<>();
        ConfigurationSection msgSection = section.getConfigurationSection("messages");
        if (msgSection != null) {
            for (String msgKey : msgSection.getKeys(false)) {
                messages.put(msgKey, msgSection.getString(msgKey, ""));
            }
        }
        return new SkillConfig(key, lore, action, chance, equipmentSlot, cooldown, group,
                permission, variable, variableMin, manaCost, castSkill, messages);
    }

    // Getters
    public String getKey() { return key; }
    public String getLore() { return lore; }
    public String getAction() { return action; }
    public int getChance() { return chance; }
    public String getEquipmentSlot() { return equipmentSlot; }
    public int getCooldown() { return cooldown; }
    public String getGroup() { return group; }
    public String getPermission() { return permission; }
    public String getVariable() { return variable; }
    public double getVariableMin() { return variableMin; }
    public int getManaCost() { return manaCost; }
    public String getCastSkill() { return castSkill; }
    public String getMessage(String type) { return messages.getOrDefault(type, ""); }
    public String getChanceFailMessage() { return messages.getOrDefault("chance-fail", ""); }
}