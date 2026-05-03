package com.hgloreskill;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import java.util.*;

public class ManaManager {
    private final Main plugin;
    private final StorageManager storage;
    // 缓存当前法力值和手动覆盖的最大法力值
    private final Map<UUID, int[]> manaCache = new HashMap<>(); // {current_mana, manual_max_mana}  manual=-1表示无手动覆盖
    private final Map<UUID, Long> lastRegenTimes = new HashMap<>();

    private int baseMaxMana;
    private int regenAmount;
    private double defaultRegenInterval;
    private final Map<String, Double> groupRegenIntervals = new HashMap<>();
    private final Map<String, Integer> groupMaxManas = new HashMap<>();
    private int taskId;

    public ManaManager(Main plugin, StorageManager storage) {
        this.plugin = plugin;
        this.storage = storage;
        loadConfigValues();
    }

    public void loadConfigValues() {
        ConfigurationSection manaSec = plugin.getConfig().getConfigurationSection("mana");
        if (manaSec != null) {
            baseMaxMana = manaSec.getInt("base-max-mana", 100);
            regenAmount = manaSec.getInt("regen-amount", 1);
            defaultRegenInterval = manaSec.getDouble("regen-interval", 2);

            groupRegenIntervals.clear();
            groupMaxManas.clear();
            ConfigurationSection groups = manaSec.getConfigurationSection("permission-groups");
            if (groups != null) {
                for (String key : groups.getKeys(false)) {
                    ConfigurationSection gs = groups.getConfigurationSection(key);
                    if (gs != null) {
                        double interval = gs.getDouble("regen-interval", defaultRegenInterval);
                        int maxMana = gs.getInt("max-mana", baseMaxMana);
                        groupRegenIntervals.put(key, interval);
                        groupMaxManas.put(key, maxMana);
                    }
                }
            }
        }
        // 不再需要手动刷新在线玩家，因为最大法力值会动态计算
    }

    // ----- 公共API -----
    public int getMana(UUID uuid) {
        loadIfAbsent(uuid);
        return manaCache.get(uuid)[0];
    }

    public int getMaxMana(UUID uuid) {
        loadIfAbsent(uuid);
        int manualMax = manaCache.get(uuid)[1];
        if (manualMax > 0) return manualMax; // 管理员手动设置过

        // 动态计算
        Player player = Bukkit.getPlayer(uuid);
        return calculateMaxMana(player);
    }

    public void setMana(UUID uuid, int amount) {
        loadIfAbsent(uuid);
        int max = getMaxMana(uuid);
        int newMana = Math.max(0, Math.min(amount, max));
        manaCache.get(uuid)[0] = newMana;
        saveToStorage(uuid);
    }

    public void addMana(UUID uuid, int amount) {
        setMana(uuid, getMana(uuid) + amount);
    }

    public void removeMana(UUID uuid, int amount) {
        addMana(uuid, -amount);
    }

    public void setMaxMana(UUID uuid, int newMax) {
        loadIfAbsent(uuid);
        manaCache.get(uuid)[1] = newMax;
        int cur = getMana(uuid);
        if (cur > newMax && newMax > 0) manaCache.get(uuid)[0] = newMax;
        saveToStorage(uuid);
    }

    public double getRegenInterval(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) {
            for (Map.Entry<String, Double> entry : groupRegenIntervals.entrySet()) {
                if (player.hasPermission(entry.getKey())) {
                    return entry.getValue();
                }
            }
        }
        return defaultRegenInterval;
    }

    public long getTimeToNextRegen(UUID uuid) {
        long now = System.currentTimeMillis();
        Long last = lastRegenTimes.get(uuid);
        double interval = getRegenInterval(uuid) * 1000;
        if (last == null) {
            lastRegenTimes.put(uuid, now);
            return (long) interval;
        }
        long elapsed = now - last;
        if (elapsed >= interval) return 0;
        return (long) (interval - elapsed);
    }

    // ----- 恢复任务（自动根据当前权限调整） -----
    public void startRegenTask() {
        taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
            long now = System.currentTimeMillis();
            for (Player player : Bukkit.getOnlinePlayers()) {
                UUID uuid = player.getUniqueId();
                int max = getMaxMana(uuid); // 动态计算
                int cur = getMana(uuid);
                if (cur >= max) continue;
                double interval = getRegenInterval(uuid) * 1000;
                Long last = lastRegenTimes.get(uuid);
                if (last == null) {
                    lastRegenTimes.put(uuid, now);
                    continue;
                }
                if (now - last >= interval) {
                    int newMana = Math.min(cur + regenAmount, max);
                    manaCache.get(uuid)[0] = newMana;
                    saveToStorage(uuid);
                    lastRegenTimes.put(uuid, now);
                }
            }
        }, 20L, 20L);
    }

    public void stopRegenTask() {
        if (taskId != 0) Bukkit.getScheduler().cancelTask(taskId);
    }

    // ----- 内部方法 -----
    private void loadIfAbsent(UUID uuid) {
        if (!manaCache.containsKey(uuid)) {
            int[] data = storage.loadManaData(uuid);
            manaCache.put(uuid, data);
        }
    }

    private void saveToStorage(UUID uuid) {
        int[] data = manaCache.get(uuid);
        if (data != null) {
            storage.saveManaData(uuid, data[0], data[1]);
        }
    }

    public void removeFromCache(UUID uuid) {
        manaCache.remove(uuid);
    }

    private int calculateMaxMana(Player player) {
        if (player == null) return baseMaxMana;
        for (Map.Entry<String, Integer> entry : groupMaxManas.entrySet()) {
            if (player.hasPermission(entry.getKey())) {
                return entry.getValue();
            }
        }
        return baseMaxMana;
    }
}