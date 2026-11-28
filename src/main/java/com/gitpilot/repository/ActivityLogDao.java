package com.gitpilot.repository;

import com.gitpilot.model.ActivityLogEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Registro de operações Git executadas (auditoria).
 */
public class ActivityLogDao {

    private final Connection connection;

    public ActivityLogDao(DatabaseManager db) {
        this.connection = db.getConnection();
    }

    public void insert(ActivityLogEntry entry) {
        synchronized (connection) {
            String sql = "INSERT INTO activity_log "
                    + "(occurred_at, repository_name, repository_path, operation, success, message) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setLong(1, entry.getTimestamp());
                ps.setString(2, entry.getRepositoryName());
                ps.setString(3, entry.getRepositoryPath());
                ps.setString(4, entry.getOperation());
                ps.setInt(5, entry.isSuccess() ? 1 : 0);
                ps.setString(6, entry.getMessage());
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao registrar atividade: " + e.getMessage(), e);
            }
        }
    }

    public List<ActivityLogEntry> findRecent(int limit) {
        synchronized (connection) {
            List<ActivityLogEntry> list = new ArrayList<>();
            String sql = "SELECT id, occurred_at, repository_name, repository_path, operation, success, message "
                    + "FROM activity_log ORDER BY occurred_at DESC LIMIT ?";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setInt(1, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ActivityLogEntry e = new ActivityLogEntry();
                        e.setId(rs.getInt("id"));
                        e.setTimestamp(rs.getLong("occurred_at"));
                        e.setRepositoryName(rs.getString("repository_name"));
                        e.setRepositoryPath(rs.getString("repository_path"));
                        e.setOperation(rs.getString("operation"));
                        e.setSuccess(rs.getInt("success") == 1);
                        e.setMessage(rs.getString("message"));
                        list.add(e);
                    }
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao ler atividades: " + e.getMessage(), e);
            }
            return list;
        }
    }
}
