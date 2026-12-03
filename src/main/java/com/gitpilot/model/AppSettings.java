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
    private String branchPattern = BranchPattern.DEFAULT_KEY;
    private String editorCommand = "";
    private String giteaUrl = "";
    private String giteaUser = "";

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

    /** Formato do nome das novas branches (chave de {@link BranchPattern}). */
    public String getBranchPattern() {
        return branchPattern;
    }

    public void setBranchPattern(String branchPattern) {
        this.branchPattern = BranchPattern.fromKey(branchPattern).getKey();
    }

    /** Comando usado para abrir o projeto no editor (ex.: {@code code} ou caminho do .exe). */
    public String getEditorCommand() {
        return editorCommand;
    }

    public void setEditorCommand(String editorCommand) {
        this.editorCommand = editorCommand == null ? "" : editorCommand.trim();
    }

    /** URL base do servidor Gitea (sem token; o token fica no Windows Credential Manager). */
    public String getGiteaUrl() {
        return giteaUrl;
    }

    public void setGiteaUrl(String giteaUrl) {
        this.giteaUrl = giteaUrl == null ? "" : giteaUrl.trim();
    }

    public String getGiteaUser() {
        return giteaUser;
    }

    public void setGiteaUser(String giteaUser) {
        this.giteaUser = giteaUser == null ? "" : giteaUser.trim();
    }
}
