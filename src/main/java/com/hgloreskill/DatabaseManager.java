package com.hgloreskill;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

public class DatabaseManager {
    private final Main plugin;
    private HikariDataSource dataSource;

    public DatabaseManager(Main plugin) {
        this.plugin = plugin;
    }

    public boolean init() {
        String host = plugin.getConfig().getString("mysql.host", "localhost");
        int port = plugin.getConfig().getInt("mysql.port", 3306);
        String database = plugin.getConfig().getString("mysql.database", "minecraft");
        String user = plugin.getConfig().getString("mysql.username", "root");
        String pass = plugin.getConfig().getString("mysql.password", "");
        String prefix = plugin.getConfig().getString("mysql.table-prefix", "hgloreskill_");

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        config.setUsername(user);
        config.setPassword(pass);
        config.setMaximumPoolSize(10);
        config.setConnectionTimeout(5000);
        try {
            dataSource = new HikariDataSource(config);
            // 创建表
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "CREATE TABLE IF NOT EXISTS " + prefix + "mana (" +
                                 "uuid VARCHAR(36) PRIMARY KEY, " +
                                 "mana INT NOT NULL DEFAULT 100, " +
                                 "max_mana INT NOT NULL DEFAULT 100" +
                                 ");")) {
                stmt.executeUpdate();
            }
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("无法连接数据库: " + e.getMessage());
            return false;
        }
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public void close() {
        if (dataSource != null) dataSource.close();
    }

    public int[] loadManaData(UUID uuid) {
        String prefix = plugin.getConfig().getString("mysql.table-prefix", "hgloreskill_");
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT mana, max_mana FROM " + prefix + "mana WHERE uuid = ?")) {
            stmt.setString(1, uuid.toString());
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return new int[]{rs.getInt("mana"), rs.getInt("max_mana")};
            } else {
                int baseMax = plugin.getConfig().getInt("mana.base-max-mana", 100);
                saveManaData(uuid, baseMax, baseMax);  // 初始化记录
                return new int[]{baseMax, baseMax};
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("读库失败: " + e.getMessage());
        }
        return new int[]{100, 100};
    }

    public void saveManaData(UUID uuid, int mana, int maxMana) {
        String prefix = plugin.getConfig().getString("mysql.table-prefix", "hgloreskill_");
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "INSERT INTO " + prefix + "mana (uuid, mana, max_mana) VALUES (?, ?, ?) " +
                             "ON DUPLICATE KEY UPDATE mana = VALUES(mana), max_mana = VALUES(max_mana)")) {
            stmt.setString(1, uuid.toString());
            stmt.setInt(2, mana);
            stmt.setInt(3, maxMana);
            stmt.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("保存法力数据失败: " + e.getMessage());
        }
    }
}