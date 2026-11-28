package com.gitpilot.repository;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Gerencia a conexao SQLite e o schema da aplicacao.
 */
public class DatabaseManager implements AutoCloseable {

    private final Connection connection;

    public DatabaseManager(File databaseFile) {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Driver SQLite nao encontrado.", e);
        }
        try {
            this.connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.getAbsolutePath());
            this.connection.setAutoCommit(true);
        } catch (SQLException e) {
            throw new IllegalStateException("Nao foi possivel abrir o banco de dados: " + e.getMessage(), e);
        }
        createSchema();
    }

    private void createSchema() {
        synchronized (connection) {
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
                st.execute("CREATE TABLE IF NOT EXISTS repositories ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + "path TEXT NOT NULL COLLATE NOCASE UNIQUE,"
                        + "name TEXT NOT NULL,"
                        + "favorite INTEGER NOT NULL DEFAULT 0,"
                        + "last_opened INTEGER NOT NULL DEFAULT 0,"
                        + "added_at INTEGER NOT NULL DEFAULT 0)");
                st.execute("CREATE TABLE IF NOT EXISTS settings ("
                        + "key TEXT PRIMARY KEY,"
                        + "value TEXT)");
                st.execute("CREATE TABLE IF NOT EXISTS activity_log ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + "occurred_at INTEGER NOT NULL,"
                        + "repository_name TEXT,"
                        + "repository_path TEXT,"
                        + "operation TEXT,"
                        + "success INTEGER NOT NULL DEFAULT 1,"
                        + "message TEXT)");
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao criar o schema: " + e.getMessage(), e);
            }
        }
    }

    public Connection getConnection() {
        return connection;
    }

    @Override
    public void close() {
        synchronized (connection) {
            try {
                if (!connection.isClosed()) {
                    connection.close();
                }
            } catch (SQLException ignored) {
                // encerramento
            }
        }
    }
}
