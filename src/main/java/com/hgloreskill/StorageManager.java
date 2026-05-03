package com.hgloreskill;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

public class StorageManager {
    private final Main plugin;
    private final String mode;            // "mysql" or "local"
    private HikariDataSource dataSource;  // mysql only
    private File dataFile;                // local only
    private YamlConfiguration dataYaml;   // local only
    private final String prefix;

    public StorageManager(Main plugin) {
        this.plugin = plugin;
        this.mode = plugin.getConfig().getString("storage.type", "local").toLowerCase();
        this.prefix = plugin.getConfig().getString("mysql.table-prefix", "hgloreskill_");
    }

    /**
     * 初始化存储，若选择 MySQL 则尝试连接，失败回退到本地存储
     */
    public boolean init() {
        if (mode.equals("mysql")) {
            return initMySQL();
        } else {
            initLocal();
            return true;
        }
    }

    private boolean initMySQL() {
        String host = plugin.getConfig().getString("mysql.host", "localhost");
        int port = plugin.getConfig().getInt("mysql.port", 3306);
        String database = plugin.getConfig().getString("mysql.database", "minecraft");
        String user = plugin.getConfig().getString("mysql.username", "root");
        String pass = plugin.getConfig().getString("mysql.password", "");

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database +
                "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        config.setUsername(user);
        config.setPassword(pass);
        config.setMaximumPoolSize(10);
        config.setConnectionTimeout(5000);
        try {
            dataSource = new HikariDataSource(config);
            // 建表（字段：uuid, mana, manual_max_mana）
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "CREATE TABLE IF NOT EXISTS " + prefix + "mana (" +
                                 "uuid VARCHAR(36) PRIMARY KEY, " +
                                 "mana INT NOT NULL DEFAULT 100, " +
                                 "manual_max_mana INT NOT NULL DEFAULT -1" +
                                 ");")) {
                stmt.executeUpdate();
            }
            plugin.getLogger().info("MySQL 存储已连接");
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("无法连接 MySQL，已回退至本地存储: " + e.getMessage());
            initLocal();
            return true;
        }
    }

    private void initLocal() {
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.createNewFile();
            } catch (IOException ignored) {}
        }
        dataYaml = YamlConfiguration.loadConfiguration(dataFile);
        plugin.getLogger().info("本地文件存储已启用");
    }

    /**
     * 读取玩家的法力数据：{当前法力, 手动最大法力值}，手动最大法力值为 -1 表示无手动覆盖
     */
    public int[] loadManaData(UUID uuid) {
        if (mode.equals("mysql") && dataSource != null) {
            return loadManaMySQL(uuid);
        } else {
            return loadManaLocal(uuid);
        }
    }

    /**
     * 保存法力数据
     */
    public void saveManaData(UUID uuid, int mana, int manualMax) {
        if (mode.equals("mysql") && dataSource != null) {
            saveManaMySQL(uuid, mana, manualMax);
        } else {
            saveManaLocal(uuid, mana, manualMax);
        }
    }

    // ----------------- MySQL 实现 -----------------
    private int[] loadManaMySQL(UUID uuid) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT mana, manual_max_mana FROM " + prefix + "mana WHERE uuid = ?")) {
            stmt.setString(1, uuid.toString());
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return new int[]{rs.getInt("mana"), rs.getInt("manual_max_mana")};
            } else {
                int baseMax = plugin.getConfig().getInt("mana.base-max-mana", 100);
                saveManaMySQL(uuid, baseMax, -1);
                return new int[]{baseMax, -1};
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("MySQL 读取法力数据失败: " + e.getMessage());
        }
        return new int[]{100, -1};
    }

    private void saveManaMySQL(UUID uuid, int mana, int manualMax) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "INSERT INTO " + prefix + "mana (uuid, mana, manual_max_mana) VALUES (?, ?, ?) " +
                             "ON DUPLICATE KEY UPDATE mana = VALUES(mana), manual_max_mana = VALUES(manual_max_mana)")) {
            stmt.setString(1, uuid.toString());
            stmt.setInt(2, mana);
            stmt.setInt(3, manualMax);
            stmt.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("MySQL 保存法力数据失败: " + e.getMessage());
        }
    }

    // ----------------- 本地文件实现 -----------------
    private int[] loadManaLocal(UUID uuid) {
        if (!dataYaml.contains(uuid.toString())) {
            int baseMax = plugin.getConfig().getInt("mana.base-max-mana", 100);
            dataYaml.set(uuid + ".mana", baseMax);
            dataYaml.set(uuid + ".manual_max_mana", -1);
            saveLocalFile();
            return new int[]{baseMax, -1};
        }
        int mana = dataYaml.getInt(uuid + ".mana");
        int manualMax = dataYaml.getInt(uuid + ".manual_max_mana", -1);
        return new int[]{mana, manualMax};
    }

    private void saveManaLocal(UUID uuid, int mana, int manualMax) {
        dataYaml.set(uuid + ".mana", mana);
        dataYaml.set(uuid + ".manual_max_mana", manualMax);
        saveLocalFile();
    }

    private void saveLocalFile() {
        try {
            dataYaml.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("本地数据保存失败: " + e.getMessage());
        }
    }

    /**
     * 关闭数据库连接池（仅 MySQL 模式）
     */
    public void close() {
        if (dataSource != null) {
            dataSource.close();
        }
    }
}