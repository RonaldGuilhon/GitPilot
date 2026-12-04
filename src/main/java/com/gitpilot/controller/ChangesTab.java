package com.gitpilot.controller;

import com.gitpilot.model.BranchType;
import com.gitpilot.model.RepositoryStatus;
import com.gitpilot.model.StatusEntry;
import com.gitpilot.service.AppContext;
import com.gitpilot.service.WorkspaceService;
import com.gitpilot.util.Async;
import com.gitpilot.util.PopupFixer;
import com.gitpilot.util.UiUtils;
import com.gitpilot.view.DiffView;

import javafx.collections.FXCollections;
import javafx.collections.ObservableSet;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.input.KeyCode;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Aba de controle de alterações: stage/unstage, diff e commit.
 */
public class ChangesTab {

    private final AppContext context;
    private final WorkspaceService workspace;

    private final BorderPane root = new BorderPane();
    private final ListView<StatusEntry> fileList = new ListView<>();
    private final ObservableSet<String> checkedPaths =
            FXCollections.observableSet(new LinkedHashSet<String>());
    private enum SelectionAfter { KEEP, CLEAR, SELECT_ALL }
    private SelectionAfter pendingSelection = SelectionAfter.KEEP;
    private final DiffView diffView = new DiffView();
    private final TextArea messageArea = new TextArea();
    private final Label summaryLabel = new Label();
    private final Label conflictLabel = new Label();
    private final Label authorLabel = new Label();
    private final ComboBox<BranchType> commitTypeBox = new ComboBox<>();
    private final Label commitHint = new Label();
    private final Button commitButton = new Button("Criar commit");
    private final Button commitAndStageButton = new Button("Preparar e commitar");
    private final TabPane changeTabs = new TabPane();
    private final Tab diffTab = new Tab("Diff");

    public ChangesTab(AppContext context, WorkspaceService workspace) {
        this.context = context;
        this.workspace = workspace;
        PopupFixer.watchComboBox(commitTypeBox);

        fileList.setItems(workspace.changedFiles());
        fileList.getSelectionModel().setSelectionMode(javafx.scene.control.SelectionMode.SINGLE);
        fileList.setCellFactory(lv -> new StatusCell(checkedPaths));
        fileList.getSelectionModel().selectedItemProperty().addListener((o, old, sel) -> showDiff(sel));
        VBox.setVgrow(fileList, Priority.ALWAYS);

        Button stageSelected = new Button("Preparar selecionados");
        UiUtils.tooltip(stageSelected,
                "Prepara apenas os arquivos com checkbox marcado para entrar no próximo commit.");
        stageSelected.setOnAction(e -> stageSelected());
        Button unstageSelected = new Button("Despreparar selecionados");
        UiUtils.tooltip(unstageSelected,
                "Remove da área de preparação os arquivos com checkbox marcado, mantendo as alterações no disco.");
        unstageSelected.setOnAction(e -> unstageSelected());
        Button stageAll = new Button("Preparar tudo");
        UiUtils.tooltip(stageAll,
                "Prepara todas as alterações e arquivos novos para o próximo commit. "
                        + "Todos os checkboxes são marcados automaticamente.");
        stageAll.setOnAction(e -> {
            selectAll();
            runGit("Preparar tudo", () -> context.getGitService().stageAll(dir()));
        });
        Button unstageAll = new Button("Despreparar tudo");
        UiUtils.tooltip(unstageAll,
                "Desfaz a preparação de todos os arquivos sem apagar as alterações. "
                        + "Todos os checkboxes são desmarcados automaticamente.");
        unstageAll.setOnAction(e -> {
            clearSelection();
            runGit("Despreparar tudo", () -> context.getGitService().unstageAll(dir()));
        });
        Button discard = new Button("Descartar alterações");
        discard.getStyleClass().add("danger-button");
        UiUtils.tooltip(discard,
                "CUIDADO: descarta as alterações locais dos arquivos com checkbox marcado. "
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

        changeTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        changeTabs.getStyleClass().add("workspace-tabs");
        Tab filesTab = new Tab("Arquivos", left);
        diffTab.setContent(diffView);
        filesTab.setClosable(false);
        diffTab.setClosable(false);
        filesTab.setTooltip(new Tooltip("Arquivos alterados; marque checkboxes para stage/unstage/descartar."));
        diffTab.setTooltip(new Tooltip("Diferença do arquivo selecionado."));
        changeTabs.getTabs().addAll(filesTab, diffTab);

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

        commitAndStageButton.getStyleClass().add("primary-button");
        UiUtils.tooltip(commitAndStageButton,
                "Marca os arquivos selecionados (checkbox), prepara e cria o commit numa única ação. "
                        + "Se nada estiver marcado, commita o que já está preparado.");
        commitAndStageButton.setOnAction(e -> commitSelected());
        commitAndStageButton.disableProperty().bind(workspace.busyProperty());

        Region commitSpacer = spacer();
        HBox commitBar = new HBox(10, authorLabel, commitSpacer, commitAndStageButton, commitButton);
        commitBar.setAlignment(Pos.CENTER_LEFT);
        commitBar.setPadding(new Insets(6, 0, 0, 0));

        VBox bottom = new VBox(6, typeBar, messageArea, commitBar);
        bottom.setPadding(new Insets(10, 12, 12, 12));

        root.setTop(toolbar);
        root.setCenter(changeTabs);
        root.setBottom(bottom);
        root.getStyleClass().add("changes-pane");

        workspace.changedFiles().addListener((javafx.collections.ListChangeListener<StatusEntry>) c -> {
            applyPendingSelection();
            updateCounters();
        });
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
        changeTabs.getSelectionModel().select(diffTab);
    }

    private void stageSelected() {
        List<StatusEntry> selected = selected();
        if (selected.isEmpty()) {
            UiUtils.warn("Stage", "Marque ao menos um arquivo com o checkbox.");
            return;
        }
        List<String> paths = paths(selected);
        clearSelection();
        runGit("Stage", () -> context.getGitService().stage(dir(), paths));
    }

    private void unstageSelected() {
        List<StatusEntry> selected = selected();
        if (selected.isEmpty()) {
            UiUtils.warn("Unstage", "Marque ao menos um arquivo com o checkbox.");
            return;
        }
        List<String> paths = paths(selected);
        clearSelection();
        runGit("Unstage", () -> context.getGitService().unstage(dir(), paths));
    }

    private void discardSelected() {
        List<StatusEntry> selected = selected();
        if (selected.isEmpty()) {
            UiUtils.warn("Descartar", "Marque ao menos um arquivo com o checkbox.");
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
                "Descartar as alterações locais dos arquivos marcados?\n"
                        + "Esta operação não pode ser desfeita.")) {
            return;
        }
        clearSelection();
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
        if (status != null && status.hasConflicts()) {
            UiUtils.warn("Commit", "Há conflitos de merge não resolvidos. Resolva antes de commitar.");
            return;
        }
        if (status == null || status.getStagedCount() == 0) {
            UiUtils.warn("Commit", "Nenhuma alteração preparada. Faça o stage dos arquivos desejados.");
            return;
        }
        workspace.runOperation("Commit",
                () -> context.getGitService().commit(dir, message),
                () -> messageArea.clear());
    }

    /** Stage + commit numa única ação usando os checkboxes; se nada marcado, commita o que já está preparado. */
    private void commitSelected() {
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
        if (status != null && status.hasConflicts()) {
            UiUtils.warn("Commit", "Há conflitos de merge não resolvidos. Resolva antes de commitar.");
            return;
        }
        List<StatusEntry> selected = selected();
        int stagedCount = status == null ? 0 : status.getStagedCount();
        if (selected.isEmpty() && stagedCount == 0) {
            UiUtils.warn("Commit", "Marque arquivos ou faça o stage antes de commitar.");
            return;
        }
        final List<String> pathsToStage = paths(selected);
        workspace.runOperation("Preparar e commitar", () -> {
            if (!pathsToStage.isEmpty()) {
                context.getGitService().stage(dir, pathsToStage);
            }
            context.getGitService().commit(dir, message);
        }, () -> messageArea.clear());
    }

    private void runGit(String operation, Runnable task) {
        if (dir() == null) {
            UiUtils.warn("GitPilot", "Nenhum repositório aberto.");
            return;
        }
        workspace.runOperation(operation, task);
    }

    /** Marca todos os arquivos da lista (usado por "Preparar tudo"). */
    private void selectAll() {
        checkedPaths.clear();
        for (StatusEntry e : fileList.getItems()) {
            if (e != null) {
                checkedPaths.add(e.getCommandPath());
            }
        }
        pendingSelection = SelectionAfter.SELECT_ALL;
        fileList.refresh();
    }

    /** Desmarca todos os arquivos da lista (usado por "Despreparar tudo"). */
    private void clearSelection() {
        checkedPaths.clear();
        pendingSelection = SelectionAfter.CLEAR;
        fileList.refresh();
    }

    /** Reaplica a seleção pendente após a lista ser atualizada pelo Git. */
    private void applyPendingSelection() {
        List<String> current = new ArrayList<>();
        for (StatusEntry e : fileList.getItems()) {
            if (e != null) {
                current.add(e.getCommandPath());
            }
        }
        SelectionAfter action = pendingSelection;
        pendingSelection = SelectionAfter.KEEP;
        if (action == SelectionAfter.SELECT_ALL) {
            checkedPaths.clear();
            checkedPaths.addAll(current);
        } else if (action == SelectionAfter.CLEAR) {
            checkedPaths.clear();
        } else {
            // Atualizações normais preservam as marcações dos arquivos que continuam na lista.
            checkedPaths.retainAll(current);
        }
        fileList.refresh();
    }

    /** Arquivos marcados pelos checkboxes, na ordem em que aparecem na lista. */
    private List<StatusEntry> selected() {
        List<StatusEntry> result = new ArrayList<>();
        for (StatusEntry e : fileList.getItems()) {
            if (e != null && checkedPaths.contains(e.getCommandPath())) {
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

    /** Célula com checkbox de seleção e destaque do tipo de alteração. */
    private static final class StatusCell extends ListCell<StatusEntry> {

        private final ObservableSet<String> checkedPaths;
        private final CheckBox check = new CheckBox();
        private final Label label = new Label();
        private final HBox box = new HBox(8, check, label);

        private StatusCell(ObservableSet<String> checkedPaths) {
            this.checkedPaths = checkedPaths;
            label.setWrapText(false);
            UiUtils.setTooltip(check, "Marque para aplicar as ações de stage, unstage ou descartar "
                    + "a este arquivo.");
            check.setOnAction(e -> {
                StatusEntry item = getItem();
                if (item == null || isEmpty()) {
                    return;
                }
                if (check.isSelected()) {
                    checkedPaths.add(item.getCommandPath());
                } else {
                    checkedPaths.remove(item.getCommandPath());
                }
            });
        }

        @Override
        protected void updateItem(StatusEntry item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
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
            check.setSelected(checkedPaths.contains(item.getCommandPath()));
            label.setText("[" + badge + "] " + item.getPath()
                    + "    (" + item.getKind().getLabel() + ")");
            label.setStyle("-fx-text-fill: " + color + ";");
            setGraphic(box);
            setText(null);
        }
    }
}
