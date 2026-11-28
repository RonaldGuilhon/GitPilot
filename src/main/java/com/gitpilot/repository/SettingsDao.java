package com.gitpilot.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/**
 * Persistencia das preferências (chave/valor).
 */
public class SettingsDao {

    private final Connection connection;

    public SettingsDao(DatabaseManager db) {
        this.connection = db.getConnection();
    }

    public Map<String, String> loadAll() {
        synchronized (connection) {
            Map<String, String> map = new HashMap<>();
            try (PreparedStatement ps = connection.prepareStatement("SELECT key, value FROM settings");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getString("key"), rs.getString("value"));
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao carregar configurações: " + e.getMessage(), e);
            }
            return map;
        }
    }

    public void put(String key, String value) {
        synchronized (connection) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO settings (key, value) VALUES (?, ?) "
                            + "ON CONFLICT(key) DO UPDATE SET value = excluded.value")) {
                ps.setString(1, key);
                ps.setString(2, value);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao salvar configuração: " + e.getMessage(), e);
            }
        }
    }
}
