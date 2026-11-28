package com.gitpilot.repository;

import com.gitpilot.model.RepositoryInfo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Persistencia dos repositorios cadastrados.
 */
public class RepositoryDao {

    private final Connection connection;

    public RepositoryDao(DatabaseManager db) {
        this.connection = db.getConnection();
    }

    public List<RepositoryInfo> findAll() {
        synchronized (connection) {
            List<RepositoryInfo> list = new ArrayList<>();
            String sql = "SELECT id, path, name, favorite, last_opened, added_at "
                    + "FROM repositories ORDER BY name COLLATE NOCASE";
            try (PreparedStatement ps = connection.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao listar repositorios: " + e.getMessage(), e);
            }
            return list;
        }
    }

    public List<RepositoryInfo> findFavorites() {
        synchronized (connection) {
            List<RepositoryInfo> list = new ArrayList<>();
            String sql = "SELECT id, path, name, favorite, last_opened, added_at "
                    + "FROM repositories WHERE favorite = 1 ORDER BY name COLLATE NOCASE";
            try (PreparedStatement ps = connection.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao listar favoritos: " + e.getMessage(), e);
            }
            return list;
        }
    }

    public List<RepositoryInfo> findRecent(int limit) {
        synchronized (connection) {
            List<RepositoryInfo> list = new ArrayList<>();
            String sql = "SELECT id, path, name, favorite, last_opened, added_at "
                    + "FROM repositories WHERE last_opened > 0 "
                    + "ORDER BY last_opened DESC LIMIT ?";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setInt(1, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao listar recentes: " + e.getMessage(), e);
            }
            return list;
        }
    }

    public RepositoryInfo findByPath(String path) {
        synchronized (connection) {
            String sql = "SELECT id, path, name, favorite, last_opened, added_at "
                    + "FROM repositories WHERE path = ? COLLATE NOCASE";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, path);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return map(rs);
                    }
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao buscar repositorio: " + e.getMessage(), e);
            }
            return null;
        }
    }

    public void insert(RepositoryInfo repo) {
        synchronized (connection) {
            String sql = "INSERT INTO repositories (path, name, favorite, last_opened, added_at) "
                    + "VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement ps = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, repo.getPath());
                ps.setString(2, repo.getName());
                ps.setInt(3, repo.isFavorite() ? 1 : 0);
                ps.setLong(4, repo.getLastOpened());
                ps.setLong(5, repo.getAddedAt());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        repo.setId(keys.getInt(1));
                    }
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao cadastrar repositorio: " + e.getMessage(), e);
            }
        }
    }

    public void updateName(int id, String name) {
        synchronized (connection) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE repositories SET name = ? WHERE id = ?")) {
                ps.setString(1, name);
                ps.setInt(2, id);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao atualizar repositorio: " + e.getMessage(), e);
            }
        }
    }

    public void setFavorite(int id, boolean favorite) {
        synchronized (connection) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE repositories SET favorite = ? WHERE id = ?")) {
                ps.setInt(1, favorite ? 1 : 0);
                ps.setInt(2, id);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao atualizar favorito: " + e.getMessage(), e);
            }
        }
    }

    public void touch(int id) {
        synchronized (connection) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE repositories SET last_opened = ? WHERE id = ?")) {
                ps.setLong(1, System.currentTimeMillis());
                ps.setInt(2, id);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao atualizar ultimo acesso: " + e.getMessage(), e);
            }
        }
    }

    public void delete(int id) {
        synchronized (connection) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM repositories WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao remover repositorio: " + e.getMessage(), e);
            }
        }
    }

    private RepositoryInfo map(ResultSet rs) throws SQLException {
        RepositoryInfo r = new RepositoryInfo();
        r.setId(rs.getInt("id"));
        r.setPath(rs.getString("path"));
        r.setName(rs.getString("name"));
        r.setFavorite(rs.getInt("favorite") == 1);
        r.setLastOpened(rs.getLong("last_opened"));
        r.setAddedAt(rs.getLong("added_at"));
        return r;
    }
}
