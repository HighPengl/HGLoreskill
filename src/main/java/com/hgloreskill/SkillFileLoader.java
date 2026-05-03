package com.hgloreskill;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class SkillFileLoader {
    public static List<SkillConfig> loadFromFolder(Main plugin) {
        List<SkillConfig> list = new ArrayList<>();
        String folderName = plugin.getConfig().getString("skills-folder", "skills");
        File folder = new File(plugin.getDataFolder(), folderName);
        if (!folder.exists()) folder.mkdirs();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml") || name.endsWith(".yaml"));
        if (files == null) return list;
        for (File file : files) {
            YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
            Set<String> keys = yml.getKeys(false);
            for (String key : keys) {
                ConfigurationSection sec = yml.getConfigurationSection(key);
                if (sec != null) {
                    try {
                        list.add(SkillConfig.loadFromConfig(key, sec));
                    } catch (Exception e) {
                        plugin.getLogger().warning("无法加载技能文件 " + file.getName() + " 中的 " + key + ": " + e.getMessage());
                    }
                }
            }
        }
        return list;
    }
}