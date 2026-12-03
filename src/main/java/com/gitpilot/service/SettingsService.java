package com.gitpilot.service;

import com.gitpilot.git.GitService;
import com.gitpilot.model.AppSettings;
import com.gitpilot.repository.SettingsDao;

import java.util.Map;

/**
 * Carrega e persiste as preferências da aplicacao.
 */
public class SettingsService {

    public static final String KEY_USER_NAME = "git.user.name";
    public static final String KEY_USER_EMAIL = "git.user.email";
    public static final String KEY_PROJECTS_DIR = "app.projects.dir";
    public static final String KEY_THEME = "app.theme";
    public static final String KEY_GIT_EXECUTABLE = "git.executable";
    public static final String KEY_CONFIRM_DESTRUCTIVE = "app.confirm.destructive";
    public static final String KEY_HISTORY_PAGE_SIZE = "app.history.pageSize";
    public static final String KEY_LAST_REPOSITORY = "app.last.repository";
    public static final String KEY_BRANCH_DEVELOPER = "app.branch.developer";
    public static final String KEY_BRANCH_PATTERN = "app.branch.pattern";
    public static final String KEY_EDITOR_COMMAND = "app.editor.command";
    public static final String KEY_GITEA_URL = "gitea.url";
    public static final String KEY_GITEA_USER = "gitea.user";

    private final SettingsDao dao;
    private final GitService git;

    public SettingsService(SettingsDao dao, GitService git) {
        this.dao = dao;
        this.git = git;
    }

    public AppSettings load() {
        Map<String, String> map = dao.loadAll();
        AppSettings s = new AppSettings();
        s.setGitUserName(valueOr(map, KEY_USER_NAME, ""));
        s.setGitUserEmail(valueOr(map, KEY_USER_EMAIL, ""));
        s.setDefaultProjectsDir(valueOr(map, KEY_PROJECTS_DIR, defaultProjectsDir()));
        s.setTheme(valueOr(map, KEY_THEME, "dark"));
        s.setGitExecutable(valueOr(map, KEY_GIT_EXECUTABLE, "git"));
        s.setConfirmDestructive(!"false".equalsIgnoreCase(valueOr(map, KEY_CONFIRM_DESTRUCTIVE, "true")));
        s.setHistoryPageSize(parseInt(valueOr(map, KEY_HISTORY_PAGE_SIZE, "200"), 200));
        s.setLastRepositoryPath(valueOr(map, KEY_LAST_REPOSITORY, ""));
        s.setBranchDeveloper(valueOr(map, KEY_BRANCH_DEVELOPER, ""));
        s.setBranchPattern(valueOr(map, KEY_BRANCH_PATTERN, com.gitpilot.model.BranchPattern.DEFAULT_KEY));
        s.setEditorCommand(valueOr(map, KEY_EDITOR_COMMAND, ""));
        s.setGiteaUrl(valueOr(map, KEY_GITEA_URL, ""));
        s.setGiteaUser(valueOr(map, KEY_GITEA_USER, ""));

        // Se não houver nome/e-mail salvos, utiliza a configuração global do Git
        if (s.getGitUserName().isEmpty()) {
            s.setGitUserName(git.configGet(null, "user.name"));
        }
        if (s.getGitUserEmail().isEmpty()) {
            s.setGitUserEmail(git.configGet(null, "user.email"));
        }
        git.setGitExecutable(s.getGitExecutable());
        return s;
    }

    public void save(AppSettings s) {
        dao.put(KEY_USER_NAME, nz(s.getGitUserName()));
        dao.put(KEY_USER_EMAIL, nz(s.getGitUserEmail()));
        dao.put(KEY_PROJECTS_DIR, nz(s.getDefaultProjectsDir()));
        dao.put(KEY_THEME, nz(s.getTheme()));
        dao.put(KEY_GIT_EXECUTABLE, nz(s.getGitExecutable()));
        dao.put(KEY_CONFIRM_DESTRUCTIVE, String.valueOf(s.isConfirmDestructive()));
        dao.put(KEY_HISTORY_PAGE_SIZE, String.valueOf(s.getHistoryPageSize()));
        dao.put(KEY_LAST_REPOSITORY, nz(s.getLastRepositoryPath()));
        dao.put(KEY_BRANCH_DEVELOPER, nz(s.getBranchDeveloper()));
        dao.put(KEY_BRANCH_PATTERN, s.getBranchPattern());
        dao.put(KEY_EDITOR_COMMAND, nz(s.getEditorCommand()));
        dao.put(KEY_GITEA_URL, nz(s.getGiteaUrl()));
        dao.put(KEY_GITEA_USER, nz(s.getGiteaUser()));

        // Aplica nome/e-mail na configuração global do Git (usado nos commits)
        if (!s.getGitUserName().isEmpty()) {
            git.configSetGlobal("user.name", s.getGitUserName());
        }
        if (!s.getGitUserEmail().isEmpty()) {
            git.configSetGlobal("user.email", s.getGitUserEmail());
        }
        git.setGitExecutable(s.getGitExecutable());
    }

    /** Persiste apenas o último repositório aberto, sem reescrever as demais preferências. */
    public void saveLastRepository(String path) {
        dao.put(KEY_LAST_REPOSITORY, nz(path));
    }

    /** Persiste apenas o usuário usado no prefixo das branches. */
    public void saveBranchDeveloper(String developer) {
        dao.put(KEY_BRANCH_DEVELOPER, nz(developer));
    }

    private String defaultProjectsDir() {
        String home = System.getProperty("user.home");
        return home == null ? "" : home + java.io.File.separator + "Documents";
    }

    private String valueOr(Map<String, String> map, String key, String fallback) {
        String v = map.get(key);
        return v == null ? fallback : v;
    }

    private int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private String nz(String value) {
        return value == null ? "" : value;
    }
}
