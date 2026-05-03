package com.hgloreskill;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CooldownManager {
    // 玩家UUID -> (组名 -> 过期时间戳)
    private final Map<UUID, Map<String, Long>> groupCooldowns = new HashMap<>();

    /**
     * 获取剩余冷却秒数，若未设置或已过期返回0
     */
    public long getRemaining(UUID uuid, String group) {
        if (group == null || group.isEmpty()) return 0;
        Map<String, Long> playerGroups = groupCooldowns.get(uuid);
        if (playerGroups == null) return 0;
        Long expiry = playerGroups.get(group);
        if (expiry == null || expiry < System.currentTimeMillis()) return 0;
        return (expiry - System.currentTimeMillis()) / 1000;
    }

    /**
     * 设置一个冷却组，seconds为冷却秒数
     */
    public void setCooldown(UUID uuid, String group, int seconds) {
        if (group == null || group.isEmpty()) return;
        long expiry = System.currentTimeMillis() + seconds * 1000L;
        groupCooldowns.computeIfAbsent(uuid, k -> new HashMap<>()).put(group, expiry);
        // 清理过期组（每次设置时可顺便清理，可选）
        groupCooldowns.get(uuid).entrySet().removeIf(e -> e.getValue() < System.currentTimeMillis());
    }
}