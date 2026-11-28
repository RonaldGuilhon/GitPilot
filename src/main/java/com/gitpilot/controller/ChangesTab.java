package com.gitpilot.controller;

import com.gitpilot.model.BranchType;
import com.gitpilot.model.RepositoryStatus;
import com.gitpilot.model.StatusEntry;
import com.gitpilot.service.AppContext;
import com.gitpilot.service.WorkspaceService;
import com.gitpilot.util.Async;
import com.gitpilot.util.UiUtils;
import com.gitpilot.view.DiffView;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.input.KeyCode;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Aba de controle de alterações: stage/unstage, diff e commit.
 */
public class ChangesTab {

    private final AppContext context;
    private final WorkspaceService workspace;

    private final BorderPane root = new BorderPane();
    private final ListView<StatusEntry> fileList = new ListView<>();
    private final DiffView diffView = new DiffView();
    private final TextArea messageArea = new TextArea();
    private final Label summaryLabel = new Label();
    private final Label conflictLabel = new Label();
    private final Label authorLabel = new Label();
    private final ComboBox<BranchType> commitTypeBox = new ComboBox<>();
    private final Label commitHint = new Label();
    private final Button commitButton = new Button("Criar commit");

    public ChangesTab(AppContext context, WorkspaceService workspace) {
        this.context = context;
        this.workspace = workspace;

        fileList.setItems(workspace.changedFiles());
        fileList.getSelectionModel().setSelectionMode(javafx.scene.control.SelectionMode.MULTIPLE);
        fileList.setCellFactory(lv -> new StatusCell());
        fileList.getSelectionModel().selectedItemProperty().addListener((o, old, sel) -> showDiff(sel));
        VBox.setVgrow(fileList, Priority.ALWAYS);

        Button stageSelected = new Button("Preparar selecionados");
        UiUtils.tooltip(stageSelected,
                "Prepara apenas os arquivos marcados na lista para entrar no próximo commit.");
        stageSelected.setOnAction(e -> stageSelected());
        Button unstageSelected = new Button("Despreparar selecionados");
        UiUtils.tooltip(unstageSelected,
                "Remove da área de preparação os arquivos marcados, mantendo as alterações no disco.");
        unstageSelected.setOnAction(e -> unstageSelected());
        Button stageAll = new Button("Preparar tudo");
        UiUtils.tooltip(stageAll,
                "Prepara todas as alterações e arquivos novos para o próximo commit.");
        stageAll.setOnAction(e -> runGit("Preparar tudo", () -> context.getGitService().stageAll(dir())));
        Button unstageAll = new Button("Despreparar tudo");
        UiUtils.tooltip(unstageAll,
                "Desfaz a preparação de todos os arquivos sem apagar as alterações.");
        unstageAll.setOnAction(e -> runGit("Despreparar tudo", () -> context.getGitService().unstageAll(dir())));
        Button discard = new Button("Descartar alterações");
        discard.getStyleClass().add("danger-button");
        UiUtils.tooltip(discard,
                "CUIDADO: descarta as alterações locais dos arquivos selecionados. "
                        + "Arquivos novos nunca são removidos por esta ação.");
        discard.setOnAction(e -> discardSelected());

        HBox toolbar = new HBox(8, stageSelected, unstageSelected, stageAll, unstageAll, spacer(), discard);
        toolbar.setPadding(new Insets(8, 12, 8, 12));
        toolbar.setAlignment(Pos.CENTER_LEFT);

        summaryLabel.getStyleClass().add("summary-label");
        conflictLabel.getStyleClass().add("conflict-label");
        conflictLabel.setVisible(false);
        conflictLabel.setManaged(false);
        HBox summary = new HBox(14, summaryLabel, conflictLabel);
        summary.setPadding(new Insets(4, 12, 4, 12));
        summary.setAlignment(Pos.CENTER_LEFT);

        VBox left = new VBox(summary, fileList);
        VBox.setVgrow(fileList, Priority.ALWAYS);

        SplitPane split = new SplitPane(left, diffView);
        split.setDividerPositions(0.38);

        messageArea.setPromptText("Descrição do commit (ex.: adiciona filtro por período) — "
                + "o prefixo é aplicado automaticamente. Ctrl + Enter cria o commit.");
        messageArea.setPrefRowCount(2);
        messageArea.setWrapText(true);
        UiUtils.tooltip(messageArea,
                "Escreva apenas a descrição. O tipo selecionado é adicionado como prefixo "
                        + "(ex.: feat: adiciona filtro por período).");
        messageArea.setOnKeyPressed(e -> {
            if ((e.isControlDown() || e.isMetaDown()) && e.getCode() == KeyCode.ENTER) {
                doCommit();
                e.consume();
            }
        });

        commitTypeBox.getItems().addAll(BranchType.creatable());
        commitTypeBox.getItems().add(BranchType.OTHER);
        commitTypeBox.getSelectionModel().select(BranchType.FEAT);
        commitTypeBox.setMaxWidth(170);
        commitTypeBox.setOnAction(e -> refreshCommitHint());
        UiUtils.tooltip(commitTypeBox,
                "Tipo do commit, sugerido a partir da branch atual. "
                        + "Será usado como prefixo: feat:, fix:, refactor:, perf: etc.");
        commitHint.getStyleClass().add("hint-label");
        refreshCommitTypeFromBranch();
        workspace.branchLabelProperty().addListener((obs, old, value) -> refreshCommitTypeFromBranch());

        HBox typeBar = new HBox(8, new Label("Tipo do commit:"), commitTypeBox, commitHint);
        typeBar.setAlignment(Pos.CENTER_LEFT);
        typeBar.setPadding(new Insets(2, 0, 0, 0));

        authorLabel.getStyleClass().add("hint-label");
        refreshAuthor();

        commitButton.getStyleClass().add("primary-button");
        UiUtils.tooltip(commitButton, "Criar commit com os arquivos preparados (Ctrl + Enter)");
        commitButton.setOnAction(e -> doCommit());
        commitButton.disableProperty().bind(workspace.busyProperty());

        Region commitSpacer = spacer();
        HBox commitBar = new HBox(10, authorLabel, commitSpacer, commitButton);
        commitBar.setAlignment(Pos.CENTER_LEFT);
        commitBar.setPadding(new Insets(6, 0, 0, 0));

        VBox bottom = new VBox(6, typeBar, messageArea, commitBar);
        bottom.setPadding(new Insets(10, 12, 12, 12));

        root.setTop(toolbar);
        root.setCenter(split);
        root.setBottom(bottom);
        root.getStyleClass().add("changes-pane");

        workspace.changedFiles().addListener((javafx.collections.ListChangeListener<StatusEntry>) c -> updateCounters());
        updateCounters();
    }

    public Node getContent() {
        return root;
    }

    /** Coloca o cursor no campo de mensagem ao entrar na aba. */
    public void focusMessage() {
        messageArea.requestFocus();
    }

    public void refreshAuthor() {
        String name = context.getSettings().getGitUserName();
        String email = context.getSettings().getGitUserEmail();
        authorLabel.setText("Autor: " + (name.isEmpty() ? "(não configurado)" : name)
                + (email.isEmpty() ? "" : " <" + email + ">"));
    }

    private void updateCounters() {
        RepositoryStatus status = workspace.getStatus();
        int staged = 0;
        int unstaged = 0;
        int untracked = 0;
        if (status != null) {
            for (StatusEntry e : status.getEntries()) {
                if (e.isStaged()) {
                    staged++;
                } else if (e.isUntracked()) {
                    untracked++;
                } else {
                    unstaged++;
                }
            }
        }
        summaryLabel.setText("Alterações: " + workspace.changedFiles().size()
                + "   |   preparadas: " + staged
                + "   |   não preparadas: " + unstaged
                + "   |   não rastreadas: " + untracked);
        boolean conflicts = status != null && status.hasConflicts();
        conflictLabel.setText("CONFLITO DE MERGE - resolva antes de commitar");
        conflictLabel.setVisible(conflicts);
        conflictLabel.setManaged(conflicts);
    }

    private void showDiff(StatusEntry entry) {
        File dir = dir();
        if (entry == null || dir == null) {
            diffView.clear();
            return;
        }
        Async.call(() -> context.getGitService().diffWorking(dir, entry),
                diffView::setDiff,
                t -> diffView.setDiff("Falha ao gerar o diff: " + t.getMessage()));
    }

    private void stageSelected() {
        List<StatusEntry> selected = selected();
        if (selected.isEmpty()) {
            UiUtils.warn("Stage", "Selecione ao menos um arquivo.");
            return;
        }
        List<String> paths = paths(selected);
        runGit("Stage", () -> context.getGitService().stage(dir(), paths));
    }

    private void unstageSelected() {
        List<StatusEntry> selected = selected();
        if (selected.isEmpty()) {
            UiUtils.warn("Unstage", "Selecione ao menos um arquivo.");
            return;
        }
        List<String> paths = paths(selected);
        runGit("Unstage", () -> context.getGitService().unstage(dir(), paths));
    }

    private void discardSelected() {
        List<StatusEntry> selected = selected();
        if (selected.isEmpty()) {
            UiUtils.warn("Descartar", "Selecione ao menos um arquivo.");
            return;
        }
        boolean onlyUntracked = true;
        for (StatusEntry e : selected) {
            if (!e.isUntracked()) {
                onlyUntracked = false;
                break;
            }
        }
        if (onlyUntracked) {
            UiUtils.warn("Descartar", "Arquivos não rastreados não sao removidos automaticamente "
                    + "pelo GitPilot. Exclua-os manualmente se necessário.");
            return;
        }
        if (context.getSettings().isConfirmDestructive()
                && !UiUtils.confirm("Descartar alterações",
                "Descartar as alterações locais dos arquivos selecionados?\n"
                        + "Esta operação não pode ser desfeita.")) {
            return;
        }
        runGit("Descartar alterações", () -> context.getGitService().discard(dir(), selected));
    }

    /** Sugere o tipo do commit a partir da branch ativa (ex.: rsimplicio/fix/x -> fix). */
    private void refreshCommitTypeFromBranch() {
        BranchType detected = BranchType.fromName(workspace.getBranchLabel());
        commitTypeBox.getSelectionModel().select(detected.isCreatable() ? detected : BranchType.FEAT);
        refreshCommitHint();
    }

    private void refreshCommitHint() {
        BranchType type = commitTypeBox.getValue();
        commitHint.setText(type == null || type == BranchType.OTHER
                ? "Sem prefixo automático."
                : "Será salvo como: " + type.getPrefix() + ": ...");
    }

    private void doCommit() {
        File dir = dir();
        if (dir == null) {
            return;
        }
        String message = BranchType.withCommitPrefix(commitTypeBox.getValue(), messageArea.getText());
        if (message.isEmpty()) {
            UiUtils.warn("Commit", "Informe a descrição do commit.");
            return;
        }
        RepositoryStatus status = workspace.getStatus();
        if (status == null || status.getStagedCount() == 0) {
            UiUtils.warn("Commit", "Nenhuma alteração preparada. Faça o stage dos arquivos desejados.");
            return;
        }
        workspace.runOperation("Commit",
                () -> context.getGitService().commit(dir, message),
                () -> messageArea.clear());
    }

    private void runGit(String operation, Runnable task) {
        if (dir() == null) {
            UiUtils.warn("GitPilot", "Nenhum repositório aberto.");
            return;
        }
        workspace.runOperation(operation, task);
    }

    private List<StatusEntry> selected() {
        List<StatusEntry> result = new ArrayList<>();
        for (StatusEntry e : fileList.getSelectionModel().getSelectedItems()) {
            if (e != null) {
                result.add(e);
            }
        }
        return result;
    }

    private List<String> paths(List<StatusEntry> entries) {
        List<String> paths = new ArrayList<>();
        for (StatusEntry e : entries) {
            paths.add(e.getCommandPath());
        }
        return paths;
    }

    private File dir() {
        return workspace.getCurrentRepository() == null ? null
                : workspace.getCurrentRepository().getDirectory();
    }

    private Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    /** Celula que destaca o tipo de alteração de cada arquivo. */
    private static final class StatusCell extends ListCell<StatusEntry> {
        @Override
        protected void updateItem(StatusEntry item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setStyle("");
                return;
            }
            String badge;
            String color;
            if (item.isConflicted()) {
                badge = "U";
                color = "#f2545b";
            } else if (item.isUntracked()) {
                badge = "?";
                color = "#8ab4f8";
            } else if (item.isStaged()) {
                badge = String.valueOf(item.getIndexStatus());
                color = "#4caf50";
            } else {
                badge = String.valueOf(item.getWorkTreeStatus());
                color = "#e0a030";
            }
            setText("[" + badge + "] " + item.getPath()
                    + "    (" + item.getKind().getLabel() + ")");
            setStyle("-fx-text-fill: " + color + ";");
        }
    }
}
