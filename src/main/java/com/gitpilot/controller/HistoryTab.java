package com.gitpilot.controller;

import com.gitpilot.model.BranchType;
import com.gitpilot.model.CommitInfo;
import com.gitpilot.model.DiffEntry;
import com.gitpilot.service.AppContext;
import com.gitpilot.service.WorkspaceService;
import com.gitpilot.util.Async;
import com.gitpilot.util.CommitGraph;
import com.gitpilot.util.PopupFixer;
import com.gitpilot.util.UiUtils;
import com.gitpilot.view.DiffView;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.File;
import java.util.Collections;
import java.util.List;

/**
 * Histórico no estilo Gitea: hash, tipo e mensagem do commit, autor, data relativa e branch.
 */
public class HistoryTab {

    private final AppContext context;
    private final WorkspaceService workspace;

    private final BorderPane root = new BorderPane();
    private final TableView<CommitInfo> table = new TableView<>();
    private final FilteredList<CommitInfo> filtered;
    private final TextField filterField = new TextField();
    private final ListView<DiffEntry> fileList = new ListView<>();
    private final DiffView diffView = new DiffView();
    private final TextArea detailArea = new TextArea();
    private final Label hashLabel = new Label();
    private final Label typeDetailLabel = new Label();
    private final Label authorLabel = new Label();
    private final Label dateLabel = new Label();
    private final Label branchDetailLabel = new Label();
    private CommitGraph graph = CommitGraph.build(Collections.<CommitInfo>emptyList());
    private final TableColumn<CommitInfo, String> graphCol = new TableColumn<>();

    public HistoryTab(AppContext context, WorkspaceService workspace) {
        this.context = context;
        this.workspace = workspace;
        this.filtered = new FilteredList<>(workspace.commits(), p -> true);

        table.setItems(filtered);
        table.setPlaceholder(new Label("Nenhum commit encontrado."));
        table.getSelectionModel().setSelectionMode(javafx.scene.control.SelectionMode.MULTIPLE);
        table.setFixedCellSize(30);

        workspace.commits().addListener((javafx.collections.ListChangeListener<CommitInfo>) c -> rebuildGraph());

        Label graphHeader = new Label("Grafo");
        UiUtils.setTooltip(graphHeader,
                "Grafo de commits: cada cor representa um ramo. Os pontos são commits e as "
                        + "linhas mostram o pai de cada um.");
        graphCol.setGraphic(graphHeader);
        graphCol.setCellFactory(column -> new GraphCell());
        graphCol.setSortable(false);
        graphCol.setResizable(false);
        graphCol.setMinWidth(60);
        graphCol.setPrefWidth(60);

        TableColumn<CommitInfo, String> hashCol = new TableColumn<>("Hash");
        hashCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getShortHash()));
        hashCol.setCellFactory(column -> new HashCell());
        hashCol.setPrefWidth(105);

        TableColumn<CommitInfo, String> typeCol = new TableColumn<>("Tipo");
        typeCol.setCellValueFactory(d -> new SimpleStringProperty(
                commitType(d.getValue()).getPrefix()));
        typeCol.setCellFactory(column -> new TypeCell());
        typeCol.setPrefWidth(95);

        TableColumn<CommitInfo, String> subjectCol = new TableColumn<>("Mensagem");
        subjectCol.setCellValueFactory(d -> new SimpleStringProperty(
                BranchType.commitDescription(d.getValue().getSubject())));
        subjectCol.setCellFactory(column -> new MessageCell());
        subjectCol.setPrefWidth(420);

        TableColumn<CommitInfo, String> authorCol = new TableColumn<>("Autor");
        authorCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAuthor()));
        authorCol.setPrefWidth(140);

        TableColumn<CommitInfo, String> dateCol = new TableColumn<>("Atualizado");
        dateCol.setCellValueFactory(d -> new SimpleStringProperty(
                UiUtils.formatRelativeDate(d.getValue().getDate())));
        dateCol.setCellFactory(column -> new RelativeDateCell());
        dateCol.setPrefWidth(120);

        TableColumn<CommitInfo, String> branchCol = new TableColumn<>("Branch");
        branchCol.setCellValueFactory(d -> new SimpleStringProperty(branchOf(d.getValue())));
        branchCol.setCellFactory(column -> new BranchCell());
        branchCol.setPrefWidth(190);

        table.getColumns().add(graphCol);
        table.getColumns().add(hashCol);
        table.getColumns().add(typeCol);
        table.getColumns().add(subjectCol);
        table.getColumns().add(authorCol);
        table.getColumns().add(dateCol);
        table.getColumns().add(branchCol);

        table.getSelectionModel().selectedItemProperty().addListener((o, old, sel) -> onCommitSelected(sel));

        filterField.setPromptText("Filtrar por hash, mensagem, autor ou branch");
        UiUtils.tooltip(filterField,
                "Filtra o histórico sem acentuação e sem diferenciar maiúsculas de minúsculas.");
        filterField.textProperty().addListener((o, old, value) -> applyFilter());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button refresh = new Button("Atualizar histórico");
        UiUtils.tooltip(refresh, "Lê novamente os commits da branch atual.");
        refresh.setOnAction(e -> workspace.refreshHistory());
        HBox toolbar = new HBox(8, filterField, spacer, refresh);
        toolbar.setPadding(new Insets(8, 12, 8, 12));
        toolbar.setAlignment(Pos.CENTER_LEFT);
        filterField.setPrefWidth(320);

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
        details.add(new Label("Tipo:"), 0, 1);
        details.add(typeDetailLabel, 1, 1);
        details.add(new Label("Autor:"), 0, 2);
        details.add(authorLabel, 1, 2);
        details.add(new Label("Atualizado:"), 0, 3);
        details.add(dateLabel, 1, 3);
        details.add(new Label("Branch:"), 0, 4);
        details.add(branchDetailLabel, 1, 4);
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

        diffView.setPrefWidth(480);

        SplitPane split = new SplitPane(table, rightPane, diffView);
        split.setDividerPositions(0.34, 0.66);

        root.setTop(toolbar);
        root.setCenter(split);
        root.getStyleClass().add("history-pane");
    }

    public Node getContent() {
        return root;
    }

    /** Foca o filtro quando a aba é selecionada pelo atalho Ctrl + F. */
    public void focusFilter() {
        filterField.requestFocus();
        filterField.selectAll();
    }

    private void applyFilter() {
        String query = normalize(filterField.getText());
        filtered.setPredicate(c -> {
            if (query.isEmpty()) {
                return true;
            }
            return normalize(c.getHash()).contains(query)
                    || normalize(c.getSubject()).contains(query)
                    || normalize(c.getAuthor()).contains(query)
                    || normalize(branchOf(c)).contains(query);
        });
        rebuildGraph();
    }

    /** Recalcula o grafo para a lista visível e ajusta a largura da coluna. */
    private void rebuildGraph() {
        graph = CommitGraph.build(filtered);
        double width = Math.max(60, graph.width());
        graphCol.setMinWidth(width);
        graphCol.setPrefWidth(width);
        graphCol.setMaxWidth(width);
        table.refresh();
    }

    private void onCommitSelected(CommitInfo commit) {
        File dir = dir();
        fileList.getItems().clear();
        diffView.clear();
        if (commit == null || dir == null) {
            hashLabel.setText("");
            typeDetailLabel.setText("");
            authorLabel.setText("");
            dateLabel.setText("");
            branchDetailLabel.setText("");
            detailArea.clear();
            return;
        }
        BranchType type = commitType(commit);
        hashLabel.setText(commit.getHash());
        typeDetailLabel.setText(type.isIdentified()
                ? type.getPrefix() + "  —  " + type.getLabel()
                : (commit.isMerge() ? "merge" : "sem tipo definido"));
        typeDetailLabel.setStyle(type.isIdentified()
                ? "-fx-text-fill: " + type.getColor() + ";" : "");
        authorLabel.setText(commit.getAuthor() + " <" + commit.getEmail() + ">");
        dateLabel.setText("Atualizado " + UiUtils.formatRelativeDate(commit.getDate())
                + " · " + UiUtils.formatDate(commit.getDate()));
        branchDetailLabel.setText(branchOf(commit));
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

    /** Tipo identificado no prefixo da mensagem; merges são tratados à parte. */
    private static BranchType commitType(CommitInfo commit) {
        return commit.isMerge() ? BranchType.OTHER
                : BranchType.fromCommitSubject(commit.getSubject());
    }

    /** Branch associada ao commit; para commits sem ref, usa a branch atual do histórico. */
    private String branchOf(CommitInfo commit) {
        String branch = commit.getBranch();
        if (!branch.isEmpty()) {
            return branch;
        }
        String current = workspace.getBranchLabel();
        return current == null || current.isEmpty() || "-".equals(current) ? "—" : current;
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String plain = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD);
        return plain.replaceAll("\\p{InCombiningDiacriticalMarks}+", "").toLowerCase();
    }

    private File dir() {
        return workspace.getCurrentRepository() == null ? null
                : workspace.getCurrentRepository().getDirectory();
    }

    /**
     * Coluna com o grafo de commits. O canvas ocupa a célula inteira (sem margens) para que
     * as linhas de uma linha da tabela se liguem exatamente às da linha seguinte.
     */
    private final class GraphCell extends TableCell<CommitInfo, String> {

        private final Canvas canvas = new Canvas();
        private final Tooltip tip = new Tooltip();

        private GraphCell() {
            getStyleClass().add("commit-graph-cell");
            tip.setWrapText(true);
            tip.setPrefWidth(300);
            tip.setMaxWidth(340);
            PopupFixer.watch(tip);
            setTooltip(tip);
            canvas.widthProperty().bind(widthProperty());
            canvas.heightProperty().bind(heightProperty());
            canvas.widthProperty().addListener((o, old, value) -> draw());
            canvas.heightProperty().addListener((o, old, value) -> draw());
            setGraphic(canvas);
        }

        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            draw();
        }

        private void draw() {
            GraphicsContext gc = canvas.getGraphicsContext2D();
            double width = canvas.getWidth();
            double height = canvas.getHeight();
            gc.clearRect(0, 0, width, height);

            CommitInfo commit = getTableRow() == null ? null : (CommitInfo) getTableRow().getItem();
            CommitGraph.Row row = isEmpty() || commit == null ? null : graph.row(commit.getHash());
            if (row == null || height <= 2) {
                return;
            }
            tip.setText("Grafo do histórico — ramo " + (row.lane() + 1)
                    + (commit.isMerge() ? " (merge)" : "") + ".");

            double cy = Math.floor(height / 2) + 0.5;
            double x = CommitGraph.laneX(row.lane());
            gc.setLineWidth(2);

            // Ramos paralelos que apenas atravessam a linha, de cima a baixo.
            for (Integer lane : row.passThroughLanes()) {
                double lx = CommitGraph.laneX(lane);
                gc.setStroke(CommitGraph.color(lane));
                gc.strokeLine(lx, 0, lx, height);
            }

            // Linha que chega ao commit, vinda do filho na linha de cima.
            if (row.hasIncoming()) {
                gc.setStroke(CommitGraph.color(row.lane()));
                gc.strokeLine(x, 0, x, cy);
            }

            // Ligação com cada pai: reta quando a faixa é a mesma, curva ao trocar de faixa.
            for (Integer lane : row.parentLanes()) {
                double px = CommitGraph.laneX(lane);
                gc.setStroke(CommitGraph.color(lane));
                if (Math.abs(px - x) < 0.5) {
                    gc.strokeLine(x, cy, px, height);
                } else {
                    gc.beginPath();
                    gc.moveTo(x, cy);
                    gc.quadraticCurveTo(x, cy + (height - cy) * 0.55, px, height);
                    gc.stroke();
                }
            }

            // Nó do commit: bolinha preenchida; em merges, um anel.
            double radius = commit.isMerge() ? 4.5 : 4;
            if (commit.isMerge()) {
                gc.setLineWidth(2.5);
                gc.setStroke(CommitGraph.color(row.lane()));
                gc.strokeOval(x - radius, cy - radius, radius * 2, radius * 2);
            } else {
                gc.setLineWidth(1);
                gc.setFill(CommitGraph.color(row.lane()));
                gc.fillOval(x - radius, cy - radius, radius * 2, radius * 2);
                gc.setStroke(CommitGraph.color(row.lane()).darker());
                gc.strokeOval(x - radius, cy - radius, radius * 2, radius * 2);
            }
        }
    }

    /** Hash com copiar para a área de transferência ao clicar. */
    private static final class HashCell extends TableCell<CommitInfo, String> {
        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            if (empty || value == null) {
                setText(null);
                setTooltip(null);
                getStyleClass().remove("mono-label");
                return;
            }
            setText(value);
            if (!getStyleClass().contains("mono-label")) {
                getStyleClass().add("mono-label");
            }
            CommitInfo commit = getTableRow() == null ? null : (CommitInfo) getTableRow().getItem();
            UiUtils.setTooltip(this, commit == null ? value
                    : "Hash completo: " + commit.getHash() + "\nClique para copiar.");
            setOnMouseClicked(e -> {
                if (commit == null) {
                    return;
                }
                ClipboardContent content = new ClipboardContent();
                content.putString(commit.getHash());
                Clipboard.getSystemClipboard().setContent(content);
                UiUtils.setTooltip(this, "Hash copiado: " + commit.getHash());
            });
        }
    }

    /** Badge colorido com o tipo do commit (feat, fix, refactor...). */
    private static final class TypeCell extends TableCell<CommitInfo, String> {
        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            if (empty || value == null || getTableRow() == null || getTableRow().getItem() == null) {
                setText(null);
                setStyle("");
                setTooltip(null);
                return;
            }
            CommitInfo commit = (CommitInfo) getTableRow().getItem();
            BranchType type = commitType(commit);
            boolean identified = type.isIdentified() && !commit.isMerge();
            String label = commit.isMerge() ? "merge"
                    : identified ? type.getPrefix() : "commit";
            setText(label);
            if (!getStyleClass().contains("commit-type-badge")) {
                getStyleClass().add("commit-type-badge");
            }
            setStyle("-fx-text-fill: " + (identified ? type.getColor() : "#9aa0a6") + ";");
            UiUtils.setTooltip(this, identified ? type.getPrefix() + ": " + type.getDescription()
                    : "Mensagem sem prefixo de tipo reconhecido.");
        }
    }

    private static final class MessageCell extends TableCell<CommitInfo, String> {
        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            if (empty || value == null) {
                setText(null);
                setTooltip(null);
                return;
            }
            setText(value);
            CommitInfo commit = getTableRow() == null ? null : (CommitInfo) getTableRow().getItem();
            UiUtils.setTooltip(this, commit == null ? value : commit.getSubject());
        }
    }

    private static final class RelativeDateCell extends TableCell<CommitInfo, String> {
        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            if (empty || value == null) {
                setText(null);
                setTooltip(null);
                return;
            }
            setText(value);
            CommitInfo commit = getTableRow() == null ? null : (CommitInfo) getTableRow().getItem();
            UiUtils.setTooltip(this, commit == null ? value : UiUtils.formatDate(commit.getDate()));
        }
    }

    private static final class BranchCell extends TableCell<CommitInfo, String> {
        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            if (empty || value == null) {
                setText(null);
                setStyle("");
                setTooltip(null);
                return;
            }
            setText(value);
            BranchType type = BranchType.fromName(value);
            setStyle(type.isIdentified() ? "-fx-text-fill: " + type.getColor() + ";" : "");
            CommitInfo commit = getTableRow() == null ? null : (CommitInfo) getTableRow().getItem();
            String refs = commit == null ? "" : commit.getDecorations();
            UiUtils.setTooltip(this, refs.isEmpty()
                    ? "Commits listados pertencem à branch exibida no seletor do cabeçalho."
                    : "Refs do commit: " + refs);
        }
    }
}
