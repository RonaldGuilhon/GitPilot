package com.gitpilot.service;

import com.gitpilot.git.GitException;
import com.gitpilot.git.GitService;
import com.gitpilot.model.BranchInfo;
import com.gitpilot.model.CommitInfo;
import com.gitpilot.model.RemoteInfo;
import com.gitpilot.model.RepositoryInfo;
import com.gitpilot.model.RepositoryStatus;
import com.gitpilot.model.StatusEntry;
import com.gitpilot.model.TagInfo;
import com.gitpilot.util.Async;
import com.gitpilot.util.UiUtils;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Estado observavel do repositório aberto. Centraliza a sincronização entre a
 * camada Git (bloqueante) e a interface JavaFX.
 */
public class WorkspaceService {

    private final GitService git;
    private final ActivityService activity;

    private final ObjectProperty<RepositoryInfo> currentRepository = new SimpleObjectProperty<>();
    private final ObjectProperty<RepositoryStatus> status = new SimpleObjectProperty<>();
    private final StringProperty branchLabel = new SimpleStringProperty("-");
    private final StringProperty syncLabel = new SimpleStringProperty("");
    private final BooleanProperty busy = new SimpleBooleanProperty(false);

    private final ObservableList<StatusEntry> changedFiles = FXCollections.observableArrayList();
    private final ObservableList<BranchInfo> branches = FXCollections.observableArrayList();
    private final ObservableList<CommitInfo> commits = FXCollections.observableArrayList();
    private final ObservableList<TagInfo> tags = FXCollections.observableArrayList();
    private final ObservableList<RemoteInfo> remotes = FXCollections.observableArrayList();

    private int historyPageSize = 200;
    private int refreshToken = 0;

    public WorkspaceService(GitService git, ActivityService activity) {
        this.git = git;
        this.activity = activity;
    }

    public GitService getGit() {
        return git;
    }

    public void setHistoryPageSize(int size) {
        this.historyPageSize = Math.max(20, size);
    }

    // ------------------------------------------------------------------
    // Propriedades
    // ------------------------------------------------------------------

    public ObjectProperty<RepositoryInfo> currentRepositoryProperty() {
        return currentRepository;
    }

    public RepositoryInfo getCurrentRepository() {
        return currentRepository.get();
    }

    public ObjectProperty<RepositoryStatus> statusProperty() {
        return status;
    }

    public StringProperty branchLabelProperty() {
        return branchLabel;
    }

    public String getBranchLabel() {
        return branchLabel.get();
    }

    public StringProperty syncLabelProperty() {
        return syncLabel;
    }

    public BooleanProperty busyProperty() {
        return busy;
    }

    public ObservableList<StatusEntry> changedFiles() {
        return changedFiles;
    }

    public ObservableList<BranchInfo> branches() {
        return branches;
    }

    public ObservableList<CommitInfo> commits() {
        return commits;
    }

    public ObservableList<TagInfo> tags() {
        return tags;
    }

    public ObservableList<RemoteInfo> remotes() {
        return remotes;
    }

    public RepositoryStatus getStatus() {
        return status.get();
    }

    // ------------------------------------------------------------------
    // Abertura / atualização
    // ------------------------------------------------------------------

    public void open(RepositoryInfo repository) {
        currentRepository.set(repository);
        refreshAll();
    }

    public void close() {
        currentRepository.set(null);
        clearAll();
    }

    public void refreshAll() {
        final RepositoryInfo repo = currentRepository.get();
        if (repo == null || repo.getDirectory() == null || !repo.getDirectory().isDirectory()) {
            clearAll();
            return;
        }
        final int token = ++refreshToken;
        busy.set(true);
        Async.call(() -> loadSnapshot(repo.getDirectory()), snapshot -> {
            if (token != refreshToken) {
                return;
            }
            applySnapshot(snapshot);
            busy.set(false);
        }, error -> {
            if (token != refreshToken) {
                return;
            }
            busy.set(false);
            clearAll();
            UiUtils.error("Falha ao atualizar o repositório", describe(error));
        });
    }

    /** Atualiza somente o histórico (mais leve após um commit). */
    public void refreshHistory() {
        final RepositoryInfo repo = currentRepository.get();
        if (repo == null) {
            return;
        }
        final int token = refreshToken;
        Async.call(() -> git.log(repo.getDirectory(), historyPageSize), list -> {
            if (token == refreshToken) {
                commits.setAll(list);
            }
        }, error -> {
            // histórico vazio não deve gerar alerta bloqueante
        });
    }

    private Snapshot loadSnapshot(File directory) {
        Snapshot s = new Snapshot();
        s.status = git.status(directory);
        s.branches = git.branches(directory);
        s.commits = git.log(directory, historyPageSize);
        s.tags = git.tags(directory);
        s.remotes = git.remotes(directory);
        return s;
    }

    private void applySnapshot(Snapshot s) {
        status.set(s.status);
        changedFiles.setAll(s.status.getEntries());
        branches.setAll(s.branches);
        commits.setAll(s.commits);
        tags.setAll(s.tags);
        remotes.setAll(s.remotes);

        String branch = s.status.getBranch();
        if (s.status.isDetached()) {
            branchLabel.set("HEAD destacado");
        } else if (branch == null || branch.isEmpty()) {
            branchLabel.set("(sem branch)");
        } else {
            branchLabel.set(branch);
        }
        syncLabel.set(buildSyncLabel(s.status));
    }

    private String buildSyncLabel(RepositoryStatus st) {
        if (st.getUpstream() == null || st.getUpstream().isEmpty()) {
            return "sem upstream configurado";
        }
        if (st.getAhead() == 0 && st.getBehind() == 0) {
            return "sincronizado com " + st.getUpstream();
        }
        StringBuilder sb = new StringBuilder();
        if (st.getAhead() > 0) {
            sb.append(st.getAhead()).append(" para enviar");
        }
        if (st.getBehind() > 0) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(st.getBehind()).append(" para receber");
        }
        return sb.toString();
    }

    private void clearAll() {
        status.set(null);
        changedFiles.clear();
        branches.clear();
        commits.clear();
        tags.clear();
        remotes.clear();
        branchLabel.set("-");
        syncLabel.set("");
    }

    // ------------------------------------------------------------------
    // Execucao de operações com auditoria
    // ------------------------------------------------------------------

    public void runOperation(String operation, Runnable gitTask) {
        runOperation(operation, gitTask, null);
    }

    public void runOperation(String operation, Runnable gitTask, Runnable onSuccess) {
        final RepositoryInfo repo = currentRepository.get();
        if (repo == null) {
            UiUtils.warn("GitPilot", "Nenhum repositório aberto.");
            return;
        }
        busy.set(true);
        Async.run(() -> {
            boolean success = true;
            String message = "OK";
            try {
                gitTask.run();
            } catch (Throwable t) {
                success = false;
                message = describe(t);
            }
            activity.log(repo, operation, success, message);
            final boolean ok = success;
            final String msg = message;
            Async.ui(() -> {
                busy.set(false);
                if (ok) {
                    if (onSuccess != null) {
                        onSuccess.run();
                    }
                } else {
                    UiUtils.error(operation, msg);
                }
                refreshAll();
            });
        });
    }

    private String describe(Throwable t) {
        if (t instanceof GitException && t.getMessage() != null) {
            return t.getMessage();
        }
        String m = t.getMessage();
        return m == null || m.isEmpty() ? t.getClass().getSimpleName() : m;
    }

    private static final class Snapshot {
        RepositoryStatus status;
        List<BranchInfo> branches = new ArrayList<>();
        List<CommitInfo> commits = new ArrayList<>();
        List<TagInfo> tags = new ArrayList<>();
        List<RemoteInfo> remotes = new ArrayList<>();
    }
}
