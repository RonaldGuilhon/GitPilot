package com.gitpilot.model;

/**
 * Preferências da aplicacao.
 */
public class AppSettings {

    private String gitUserName = "";
    private String gitUserEmail = "";
    private String defaultProjectsDir = "";
    private String theme = "dark";
    private String gitExecutable = "git";
    private boolean confirmDestructive = true;
    private int historyPageSize = 200;
    private String lastRepositoryPath = "";
    private String branchDeveloper = "";

    public String getGitUserName() {
        return gitUserName;
    }

    public void setGitUserName(String gitUserName) {
        this.gitUserName = gitUserName;
    }

    public String getGitUserEmail() {
        return gitUserEmail;
    }

    public void setGitUserEmail(String gitUserEmail) {
        this.gitUserEmail = gitUserEmail;
    }

    public String getDefaultProjectsDir() {
        return defaultProjectsDir;
    }

    public void setDefaultProjectsDir(String defaultProjectsDir) {
        this.defaultProjectsDir = defaultProjectsDir;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public String getGitExecutable() {
        return gitExecutable;
    }

    public void setGitExecutable(String gitExecutable) {
        this.gitExecutable = gitExecutable;
    }

    public boolean isConfirmDestructive() {
        return confirmDestructive;
    }

    public void setConfirmDestructive(boolean confirmDestructive) {
        this.confirmDestructive = confirmDestructive;
    }

    public int getHistoryPageSize() {
        return historyPageSize;
    }

    public void setHistoryPageSize(int historyPageSize) {
        this.historyPageSize = historyPageSize;
    }

    public String getLastRepositoryPath() {
        return lastRepositoryPath;
    }

    public void setLastRepositoryPath(String lastRepositoryPath) {
        this.lastRepositoryPath = lastRepositoryPath == null ? "" : lastRepositoryPath;
    }

    /** Usuário usado como primeiro segmento das branches (padrão do Gitea). */
    public String getBranchDeveloper() {
        return branchDeveloper;
    }

    public void setBranchDeveloper(String branchDeveloper) {
        this.branchDeveloper = branchDeveloper == null ? "" : branchDeveloper;
    }
}
