package com.hgloreskill;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public class SkillPlaceholders extends PlaceholderExpansion {
    private final ManaManager manaManager;

    public SkillPlaceholders(ManaManager manaManager) {
        this.manaManager = manaManager;
    }

    @Override
    public String getIdentifier() {
        return "skill";
    }

    @Override
    public String getAuthor() {
        return "YourName";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offlinePlayer, String params) {
        if (offlinePlayer == null) return "";
        Player player = offlinePlayer.getPlayer();
        if (player == null) return "";

        switch (params) {
            case "mana_amount":
                return String.valueOf(manaManager.getMana(player.getUniqueId()));
            case "mana_max":
                return String.valueOf(manaManager.getMaxMana(player.getUniqueId()));
            case "mana_time":
                long millis = manaManager.getTimeToNextRegen(player.getUniqueId());
                return String.valueOf((int) Math.ceil(millis / 1000.0));
            default:
                return "";
        }
    }
}