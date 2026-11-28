package com.gitpilot.controller;

import com.gitpilot.model.CommitInfo;
import com.gitpilot.model.DiffEntry;
import com.gitpilot.service.AppContext;
import com.gitpilot.service.WorkspaceService;
import com.gitpilot.util.Async;
import com.gitpilot.util.UiUtils;
import com.gitpilot.view.DiffView;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.io.File;
import java.util.List;

/**
 * Aba de histórico: lista de commits, arquivos alterados e diff.
 */
public class HistoryTab {

    private final AppContext context;
    private final WorkspaceService workspace;

    private final BorderPane root = new BorderPane();
    private final TableView<CommitInfo> table = new TableView<>();
    private final ListView<DiffEntry> fileList = new ListView<>();
    private final DiffView diffView = new DiffView();
    private final TextArea detailArea = new TextArea();
    private final Label hashLabel = new Label();
    private final Label authorLabel = new Label();
    private final Label dateLabel = new Label();

    public HistoryTab(AppContext context, WorkspaceService workspace) {
        this.context = context;
        this.workspace = workspace;

        table.setItems(workspace.commits());
        table.getSelectionModel().setSelectionMode(javafx.scene.control.SelectionMode.MULTIPLE);

        TableColumn<CommitInfo, String> hashCol = new TableColumn<>("Hash");
        hashCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getShortHash()));
        hashCol.setPrefWidth(90);

        TableColumn<CommitInfo, String> subjectCol = new TableColumn<>("Descrição");
        subjectCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getSubject()));
        subjectCol.setPrefWidth(420);

        TableColumn<CommitInfo, String> authorCol = new TableColumn<>("Autor");
        authorCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAuthor()));
        authorCol.setPrefWidth(150);

        TableColumn<CommitInfo, String> dateCol = new TableColumn<>("Data");
        dateCol.setCellValueFactory(d -> new SimpleStringProperty(
                UiUtils.formatDate(d.getValue().getDate())));
        dateCol.setPrefWidth(140);

        table.getColumns().add(hashCol);
        table.getColumns().add(subjectCol);
        table.getColumns().add(authorCol);
        table.getColumns().add(dateCol);

        table.getSelectionModel().selectedItemProperty().addListener((o, old, sel) -> onCommitSelected(sel));

        Label filesLabel = new Label("Arquivos alterados");
        filesLabel.getStyleClass().add("section-label");

        fileList.getSelectionModel().selectedItemProperty().addListener((o, old, sel) -> onFileSelected(sel));

        Button compareButton = new Button("Comparar selecionados");
        UiUtils.tooltip(compareButton,
                "Mostra a diferença entre dois commits. Selecione exatamente dois na tabela "
                        + "usando Ctrl + clique.");
        compareButton.setOnAction(e -> compareSelected());

        Button fullDiffButton = new Button("Diff completo do commit");
        UiUtils.tooltip(fullDiffButton,
                "Mostra todas as alterações do commit selecionado no painel de diff.");
        fullDiffButton.setOnAction(e -> showFullCommitDiff());

        VBox.setVgrow(fileList, Priority.ALWAYS);

        GridPane details = new GridPane();
        details.setHgap(10);
        details.setVgap(4);
        details.setPadding(new Insets(8, 12, 4, 12));
        details.add(new Label("Hash:"), 0, 0);
        details.add(hashLabel, 1, 0);
        details.add(new Label("Autor:"), 0, 1);
        details.add(authorLabel, 1, 1);
        details.add(new Label("Data:"), 0, 2);
        details.add(dateLabel, 1, 2);
        hashLabel.getStyleClass().add("mono-label");

        detailArea.setEditable(false);
        detailArea.setWrapText(true);
        detailArea.setPrefRowCount(3);
        detailArea.getStyleClass().add("message-area");

        HBox buttons = new HBox(8, fullDiffButton, compareButton);
        buttons.setPadding(new Insets(6, 12, 6, 12));
        buttons.setAlignment(Pos.CENTER_LEFT);

        VBox leftTop = new VBox(details, detailArea);
        leftTop.setPadding(new Insets(0, 12, 0, 12));

        VBox rightPane = new VBox(4, leftTop, filesLabel, fileList, buttons);
        rightPane.setPadding(new Insets(6, 0, 6, 0));
        VBox.setVgrow(fileList, Priority.ALWAYS);

        diffView.setPrefWidth(520);

        SplitPane split = new SplitPane(table, rightPane, diffView);
        split.setDividerPositions(0.34, 0.66);

        root.setCenter(split);
        root.getStyleClass().add("history-pane");
    }

    public Node getContent() {
        return root;
    }

    private void onCommitSelected(CommitInfo commit) {
        File dir = dir();
        fileList.getItems().clear();
        diffView.clear();
        if (commit == null || dir == null) {
            hashLabel.setText("");
            authorLabel.setText("");
            dateLabel.setText("");
            detailArea.clear();
            return;
        }
        hashLabel.setText(commit.getHash());
        authorLabel.setText(commit.getAuthor() + " <" + commit.getEmail() + ">");
        dateLabel.setText(UiUtils.formatDate(commit.getDate()));
        String body = commit.getSubject();
        if (commit.getBody() != null && !commit.getBody().trim().isEmpty()) {
            body = body + "\n\n" + commit.getBody().trim();
        }
        detailArea.setText(body);

        Async.call(() -> context.getGitService().commitFiles(dir, commit), entries -> {
            fileList.getItems().setAll(entries);
            if (!entries.isEmpty()) {
                fileList.getSelectionModel().selectFirst();
            }
        }, t -> UiUtils.error("Histórico", "Falha ao listar arquivos do commit: " + t.getMessage()));
    }

    private void onFileSelected(DiffEntry entry) {
        CommitInfo commit = table.getSelectionModel().getSelectedItem();
        File dir = dir();
        if (entry == null || commit == null || dir == null) {
            return;
        }
        Async.call(() -> context.getGitService().diffCommitFile(dir, commit, entry.getPath()),
                diffView::setDiff,
                t -> diffView.setDiff("Falha ao gerar o diff: " + t.getMessage()));
    }

    private void showFullCommitDiff() {
        CommitInfo commit = table.getSelectionModel().getSelectedItem();
        File dir = dir();
        if (commit == null || dir == null) {
            UiUtils.warn("Histórico", "Selecione um commit.");
            return;
        }
        Async.call(() -> context.getGitService().diffCommit(dir, commit),
                diffView::setDiff,
                t -> UiUtils.error("Histórico", t.getMessage()));
    }

    private void compareSelected() {
        List<CommitInfo> selected = table.getSelectionModel().getSelectedItems();
        if (selected.size() != 2) {
            UiUtils.warn("Comparar commits", "Selecione exatamente dois commits (Ctrl+clique).");
            return;
        }
        File dir = dir();
        if (dir == null) {
            return;
        }
        CommitInfo first = selected.get(0);
        CommitInfo second = selected.get(1);
        // Ordena: o mais antigo primeiro, para diff from -> to
        String from = first.getHash();
        String to = second.getHash();
        if (first.getDate() != null && second.getDate() != null
                && first.getDate().compareTo(second.getDate()) > 0) {
            from = second.getHash();
            to = first.getHash();
        }
        final String finalFrom = from;
        final String finalTo = to;
        diffView.setDiff("Comparando " + finalFrom.substring(0, 7) + " -> " + finalTo.substring(0, 7) + "...");
        Async.call(() -> context.getGitService().diffBetween(dir, finalFrom, finalTo),
                diffView::setDiff,
                t -> UiUtils.error("Comparar commits", t.getMessage()));
    }

    private File dir() {
        return workspace.getCurrentRepository() == null ? null
                : workspace.getCurrentRepository().getDirectory();
    }
}
