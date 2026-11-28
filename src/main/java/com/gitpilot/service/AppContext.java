package com.gitpilot.service;

import com.gitpilot.git.GitService;
import com.gitpilot.model.AppSettings;
import com.gitpilot.repository.ActivityLogDao;
import com.gitpilot.repository.DatabaseManager;
import com.gitpilot.repository.RepositoryDao;
import com.gitpilot.repository.SettingsDao;
import com.gitpilot.util.AppPaths;

/**
 * Composicao das dependencias da aplicacao (banco, Git e servicos).
 */
public class AppContext implements AutoCloseable {

    private final DatabaseManager database;
    private final RepositoryDao repositoryDao;
    private final SettingsDao settingsDao;
    private final ActivityLogDao activityLogDao;
    private final GitService gitService;
    private final RepositoryService repositoryService;
    private final SettingsService settingsService;
    private final ActivityService activityService;
    private final WorkspaceService workspaceService;

    private AppSettings settings;

    private AppContext() {
        this.database = new DatabaseManager(AppPaths.databaseFile());
        this.repositoryDao = new RepositoryDao(database);
        this.settingsDao = new SettingsDao(database);
        this.activityLogDao = new ActivityLogDao(database);
        this.gitService = new GitService();
        this.settingsService = new SettingsService(settingsDao, gitService);
        this.repositoryService = new RepositoryService(repositoryDao, gitService);
        this.activityService = new ActivityService(activityLogDao);
        this.workspaceService = new WorkspaceService(gitService, activityService);
        this.settings = settingsService.load();
        this.workspaceService.setHistoryPageSize(settings.getHistoryPageSize());
    }

    public static AppContext create() {
        return new AppContext();
    }

    public DatabaseManager getDatabase() {
        return database;
    }

    public GitService getGitService() {
        return gitService;
    }

    public RepositoryService getRepositoryService() {
        return repositoryService;
    }

    public SettingsService getSettingsService() {
        return settingsService;
    }

    public ActivityService getActivityService() {
        return activityService;
    }

    public WorkspaceService getWorkspaceService() {
        return workspaceService;
    }

    public AppSettings getSettings() {
        return settings;
    }

    public void reloadSettings() {
        this.settings = settingsService.load();
        this.workspaceService.setHistoryPageSize(settings.getHistoryPageSize());
    }

    public void saveSettings(AppSettings newSettings) {
        settingsService.save(newSettings);
        this.settings = newSettings;
        this.workspaceService.setHistoryPageSize(newSettings.getHistoryPageSize());
    }

    /** Lembrado a cada abertura de repositório para retomar o trabalho na proxima execucao. */
    public void rememberRepository(String path) {
        settings.setLastRepositoryPath(path);
        settingsService.saveLastRepository(path);
    }

    /** Lembrado para preencher automaticamente o responsável nas próximas branches. */
    public void rememberDeveloper(String developer) {
        settings.setBranchDeveloper(developer);
        settingsService.saveBranchDeveloper(developer);
    }

    @Override
    public void close() {
        database.close();
    }
}
