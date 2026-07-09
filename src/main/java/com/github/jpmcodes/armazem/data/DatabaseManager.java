package com.github.jpmcodes.armazem.data;

import com.github.jpmcodes.armazem.JArmazemPlugin;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

public class DatabaseManager {

    private final JArmazemPlugin plugin;
    private HikariDataSource dataSource;

    public DatabaseManager(JArmazemPlugin plugin) {
        this.plugin = plugin;
    }

    public void connect() {
        HikariConfig config = new HikariConfig();

        config.setJdbcUrl("jdbc:mysql://"
                + plugin.getConfig().getString("database.host", "localhost")
                + ":" + plugin.getConfig().getInt("database.port", 3306)
                + "/" + plugin.getConfig().getString("database.database", "raizlandia")
                + "?useSSL=false&characterEncoding=UTF-8"
        );

        config.setUsername(plugin.getConfig().getString("database.username", "root"));
        config.setPassword(plugin.getConfig().getString("database.password", ""));

        // Pool
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(10000);   // 10s pra obter conexão do pool
        config.setIdleTimeout(600000);        // 10min idle antes de fechar
        config.setMaxLifetime(1800000);       // 30min vida máxima de uma conexão

        // Ping de validação
        config.setConnectionTestQuery("SELECT 1");

        config.setPoolName("JArmazem-Pool");

        dataSource = new HikariDataSource(config);
        plugin.getLogger().info("[JArmazem] Pool MySQL iniciado com sucesso.");
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public void disconnect() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            plugin.getLogger().info("[JArmazem] Pool MySQL encerrado.");
        }
    }
}