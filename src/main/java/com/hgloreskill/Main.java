package com.hgloreskill;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class Main extends JavaPlugin {
    private static Main instance;
    private List<SkillConfig> skillConfigs;
    private CooldownManager cooldownManager;
    private ManaManager manaManager;
    private StorageManager storageManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        // 生成示例技能文件（如果不存在）
        generateExampleSkillFile();

        // 初始化存储（MySQL 或本地 YAML）
        storageManager = new StorageManager(this);
        if (!storageManager.init()) {
            getLogger().severe("存储初始化失败，插件将禁用！");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        cooldownManager = new CooldownManager();
        manaManager = new ManaManager(this, storageManager);
        loadAllSkills();

        Bukkit.getPluginManager().registerEvents(new SkillListener(this, manaManager), this);
        getCommand("hls").setExecutor(new HlsCommandExecutor(this));
        getCommand("hls").setTabCompleter(new HlsTabCompleter());

        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new SkillPlaceholders(manaManager).register();
        }

        manaManager.startRegenTask();
    }

    @Override
    public void onDisable() {
        if (manaManager != null) manaManager.stopRegenTask();
        if (storageManager != null) storageManager.close();
    }

    public static Main getInstance() {
        return instance;
    }

    public List<SkillConfig> getSkillConfigs() {
        return skillConfigs;
    }

    public CooldownManager getCooldownManager() {
        return cooldownManager;
    }

    public ManaManager getManaManager() {
        return manaManager;
    }

    public StorageManager getStorageManager() {
        return storageManager;
    }

    public void reloadAll() {
        reloadConfig();
        loadAllSkills();
        manaManager.loadConfigValues();
    }

    private void loadAllSkills() {
        skillConfigs = new ArrayList<>();
        // 从 config.yml 的 skills 节点加载
        ConfigurationSection cfgSkills = getConfig().getConfigurationSection("skills");
        if (cfgSkills != null) {
            for (String key : cfgSkills.getKeys(false)) {
                ConfigurationSection sec = cfgSkills.getConfigurationSection(key);
                if (sec != null) skillConfigs.add(SkillConfig.loadFromConfig(key, sec));
            }
        }
        // 从 skills/ 文件夹加载所有 yml 文件
        skillConfigs.addAll(SkillFileLoader.loadFromFolder(this));
    }

    private void generateExampleSkillFile() {
        File skillsFolder = new File(getDataFolder(), "skills");
        if (!skillsFolder.exists()) skillsFolder.mkdirs();
        File exampleFile = new File(skillsFolder, "example.yml");
        if (exampleFile.exists()) return;

        String content = """
                # ==========================================
                # HgLoreskill 技能配置文件
                # ==========================================
                # 文件名可随意（如 warrior.yml, mage.yml），插件会自动加载 skills/ 文件夹下所有 .yml 文件。
                # 每个技能以技能标识符为键，下方为具体配置。
                # 所有字段均为可选，未设置的字段将使用默认值。
                #
                # ---------- 字段说明 ----------
                # lore:                  (必填) 物品Lore中必须包含的文本，用于识别技能物品。
                # action:                (选填) 触发动作，默认为 RIGHT_CLICK。
                #                        可选值：RIGHT_CLICK, LEFT_CLICK, SHIFT_RIGHT_CLICK, SHIFT_LEFT_CLICK, DAMAGE, ATTACK
                # chance:               (选填) 触发几率，1-100 的整数，默认 100（必触发）。
                # equipment-slot:       (选填) 物品必须穿戴的槽位，默认为 HAND。
                #                        可选值：HAND（主手）, OFF_HAND（副手）, HEAD（头盔）, CHEST（胸甲）, LEGS（护腿）, FEET（靴子）
                # cooldown:             (选填) 冷却时间（秒），默认 0。
                # group:                (选填) 冷却组名，相同组名的技能共享冷却时间。
                # permission:            (选填) 所需权限节点，没有则无法触发。
                # variable:              (选填) PlaceholderAPI 变量，例如 %player_level%，用于变量检测。
                # variable-min:          (选填) 变量最少需要达到的值，不满足则无法触发。
                # mana-cost:             (选填) 释放该技能消耗的法力值。
                # cast-skill:            (必填) 触发后释放的 MythicMobs 技能名称。
                # messages:              (选填) 各种提示消息，可自定义颜色（使用 & 代码）。
                #   cast:                (选填) 技能成功释放时的消息。
                #   cooldown:            (选填) 冷却中的提示，可用 {time} 显示剩余冷却秒数。
                #   chance-fail:         (选填) 几率未触发时的提示。
                #   mana-fail:           (选填) 法力不足时的提示，可用 {required} 和 {current} 显示所需和当前法力。
                #   no-permission:       (选填) 无权限时的提示。
                #   variable-fail:       (选填) 变量不足时的提示，可用 {required} 和 {current} 显示所需和当前值。
                # ==========================================
                
                # 示例1：右键触发，稳定输出
                fireball:
                  lore: "火球术"
                  action: RIGHT_CLICK
                  chance: 100
                  equipment-slot: HAND
                  cooldown: 3
                  mana-cost: 10
                  cast-skill: "Fireball"
                  messages:
                    cast: "&6🔥 火球术！"
                    cooldown: "&c冷却中，剩余 {time} 秒"
                    mana-fail: "&c法力不足，需要 {required} (当前 {current})"

                # 示例2：潜行右键，需要权限
                holy_shield:
                  lore: "神圣护盾"
                  action: SHIFT_RIGHT_CLICK
                  chance: 100
                  equipment-slot: OFF_HAND
                  cooldown: 8
                  permission: "skill.holy"
                  mana-cost: 25
                  cast-skill: "HolyShield"
                  messages:
                    cast: "&b🛡️ 神圣护盾已激活！"
                    cooldown: "&c护盾冷却中，剩余 {time} 秒"
                    no-permission: "&c需要神圣之力才能使用此技能"

                # 示例3：受伤触发，30%几率，检测等级
                counter_attack:
                  lore: "反击"
                  action: DAMAGE
                  chance: 30
                  equipment-slot: CHEST
                  cooldown: 10
                  group: counter
                  variable: "%player_level%"
                  variable-min: 10
                  mana-cost: 15
                  cast-skill: "CounterStrike"
                  messages:
                    cast: "&c⚔️ 你触发了反击！"
                    cooldown: "&c反击冷却中，剩余 {time} 秒"
                    chance-fail: "&7反击未触发"
                    variable-fail: "&c需要等级 {required} 才能使用反击 (你当前 {current})"
                    mana-fail: "&c法力不足，需要 {required} (当前 {current})"

                # 示例4：攻击触发，50%几率，冷却组共享
                fire_strike:
                  lore: "火焰打击"
                  action: ATTACK
                  chance: 50
                  equipment-slot: HAND
                  cooldown: 5
                  group: melee
                  mana-cost: 20
                  cast-skill: "FireStrike"
                  messages:
                    cast: "&6⚡ 火焰打击！"
                    cooldown: "&c冷却中，剩余 {time} 秒"
                    chance-fail: "&7火焰未燃起"
                    mana-fail: "&c法力不足，需要 {required} (当前 {current})"

                # 示例5：左键触发，无需法力，无冷却
                taunt:
                  lore: "嘲讽"
                  action: LEFT_CLICK
                  chance: 100
                  equipment-slot: HAND
                  cooldown: 0
                  mana-cost: 0
                  cast-skill: "Taunt"
                  messages:
                    cast: "&a👆 你对敌人发出了嘲讽！"

                # 示例6：头盔装备被动效果（DAMAGE 触发）
                thorns_helmet:
                  lore: "荆棘"
                  action: DAMAGE
                  chance: 20
                  equipment-slot: HEAD
                  cooldown: 2
                  group: thorns
                  cast-skill: "ThornsEffect"
                  messages:
                    cast: "&c💢 荆棘反伤！"
                    chance-fail: ""
                """;
        try (FileWriter writer = new FileWriter(exampleFile)) {
            writer.write(content);
            getLogger().info("已生成示例技能文件: plugins/HgLoreskill/skills/example.yml");
        } catch (IOException e) {
            getLogger().severe("无法生成示例文件: " + e.getMessage());
        }
    }
}