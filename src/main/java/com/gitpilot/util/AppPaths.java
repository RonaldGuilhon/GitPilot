package com.gitpilot.util;

import java.io.File;

/**
 * Caminhos de dados da aplicacao (pasta de configuração e banco SQLite).
 */
public final class AppPaths {

    private AppPaths() {
    }

    public static File dataDirectory() {
        String appData = System.getenv("APPDATA");
        File dir;
        if (appData != null && !appData.trim().isEmpty()) {
            dir = new File(appData, "GitPilot");
        } else {
            dir = new File(System.getProperty("user.home"), ".gitpilot");
        }
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static File databaseFile() {
        return new File(dataDirectory(), "gitpilot.db");
    }
}
