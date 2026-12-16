package com.hayzee;

import org.bukkit.configuration.ConfigurationSection;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Logger;

public class SqlStorage implements GlowingStorage {

    private static final String TIMEOUT_MILLIS = "4000";
    private static final long RETRY_MILLIS = 5000;
    private final String url;
    private final Properties login = new Properties();
    private final String table;
    private Connection connection;
    private long retryAt;

    public SqlStorage(ConfigurationSection config, Logger logger) throws ClassNotFoundException {
        Class.forName("org.mariadb.jdbc.Driver");

        table = config.getString("table", "glowing_players");

        if (!table.matches("[A-Za-z0-9_]+")) {
            throw new IllegalArgumentException("storage.mysql.table can only use letters, numbers and underscores.");
        }

        String parameters = config.getString("parameters", "");

        if (!parameters.isEmpty() && !parameters.startsWith("?")) {
            parameters = "?" + parameters;
        }

        url = "jdbc:mariadb://" + config.getString("host", "localhost") + ":" + config.getInt("port", 3306)
                + "/" + config.getString("database", "glowing") + parameters;
        login.setProperty("user", config.getString("username", "glowing"));
        login.setProperty("password", config.getString("password", ""));
        login.setProperty("connectTimeout", TIMEOUT_MILLIS);
        login.setProperty("socketTimeout", TIMEOUT_MILLIS);

        try {
            connect();
            logger.info("Connected to the glow database.");
        } catch (SQLException e) {
            logger.severe("Could not connect to the glow database, will keep trying: " + e.getMessage());
        }
    }

    @Override
    public String load(UUID uuid) throws SQLException {
        return run("SELECT choice FROM " + table + " WHERE uuid = ?", statement -> {
            statement.setString(1, uuid.toString());

            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString("choice") : null;
            }
        });
    }

    @Override
    public void save(UUID uuid, String choice) throws SQLException {
        run("REPLACE INTO " + table + " (uuid, choice) VALUES (?, ?)", statement -> {
            statement.setString(1, uuid.toString());
            statement.setString(2, choice);
            return statement.executeUpdate();
        });
    }

    @Override
    public void delete(UUID uuid) throws SQLException {
        run("DELETE FROM " + table + " WHERE uuid = ?", statement -> {
            statement.setString(1, uuid.toString());
            return statement.executeUpdate();
        });
    }

    @Override
    public boolean importsOldTeams() {
        return false;
    }

    @Override
    public synchronized void close() {
        disconnect();
    }

    private interface Query<T> {
        T run(PreparedStatement statement) throws SQLException;
    }

    private synchronized <T> T run(String sql, Query<T> query) throws SQLException {
        boolean reused = connection != null;

        try {
            return runOnce(sql, query);
        } catch (SQLException e) {
            disconnect();

            if (!reused) {
                throw e;
            }

            return runOnce(sql, query);
        }
    }

    private <T> T runOnce(String sql, Query<T> query) throws SQLException {
        if (connection == null) {
            connect();
        }

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            return query.run(statement);
        }
    }

    private void connect() throws SQLException {
        if (System.currentTimeMillis() < retryAt) {
            throw new SQLException("The glow database is unavailable, trying again shortly.");
        }

        try {
            connection = DriverManager.getConnection(url, login);

            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE TABLE IF NOT EXISTS " + table
                        + " (uuid CHAR(36) PRIMARY KEY, choice VARCHAR(64) NOT NULL) CHARACTER SET utf8mb4");
            }
        } catch (SQLException e) {
            disconnect();
            retryAt = System.currentTimeMillis() + RETRY_MILLIS;
            throw e;
        }
    }

    private void disconnect() {
        if (connection == null) {
            return;
        }

        try {
            connection.close();
        } catch (SQLException ignored) {
        }
        connection = null;
    }
}