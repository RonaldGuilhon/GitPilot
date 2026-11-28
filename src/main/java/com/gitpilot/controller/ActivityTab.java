package com.gitpilot.controller;

import com.gitpilot.model.ActivityLogEntry;
import com.gitpilot.service.AppContext;
import com.gitpilot.util.Async;
import com.gitpilot.util.UiUtils;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/**
 * Aba que torna visivel o registro de auditoria já mantido pela aplicacao.
 */
public class ActivityTab {

    private final AppContext context;

    private final BorderPane root = new BorderPane();
    private final TableView<ActivityLogEntry> table = new TableView<>();
    private final TextField filterField = new TextField();
    private final ObservableList<ActivityLogEntry> entries = FXCollections.observableArrayList();
    private final FilteredList<ActivityLogEntry> filtered = new FilteredList<>(entries);

    public ActivityTab(AppContext context) {
        this.context = context;

        Label title = new Label("Atividade recente");
        title.getStyleClass().add("panel-title");

        Button refresh = new Button("Atualizar");
        UiUtils.tooltip(refresh,
                "Lê novamente o registro de operações realizadas pelo GitPilot.");
        refresh.setOnAction(e -> refresh());

        filterField.setPromptText("Filtrar por operação, repositório ou mensagem (Ctrl + F)");
        HBox.setHgrow(filterField, Priority.ALWAYS);
        filterField.textProperty().addListener((obs, old, value) -> applyFilter());

        HBox header = new HBox(12, title, filterField, refresh);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(12, 16, 12, 16));

        TableColumn<ActivityLogEntry, String> dateCol = new TableColumn<>("Data");
        dateCol.setCellValueFactory(d -> new SimpleStringProperty(UiUtils.formatTimestamp(d.getValue().getTimestamp())));
        dateCol.setPrefWidth(150);

        TableColumn<ActivityLogEntry, String> repoCol = new TableColumn<>("Repositório");
        repoCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getRepositoryName()));
        repoCol.setPrefWidth(170);

        TableColumn<ActivityLogEntry, String> operationCol = new TableColumn<>("Operação");
        operationCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getOperation()));
        operationCol.setPrefWidth(160);

        TableColumn<ActivityLogEntry, String> statusCol = new TableColumn<>("Resultado");
        statusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().isSuccess() ? "OK" : "Falha"));
        statusCol.setPrefWidth(90);

        TableColumn<ActivityLogEntry, String> messageCol = new TableColumn<>("Detalhes");
        messageCol.setCellValueFactory(d -> new SimpleStringProperty(singleLine(d.getValue().getMessage())));
        messageCol.setPrefWidth(400);

        table.getColumns().addAll(dateCol, repoCol, operationCol, statusCol, messageCol);
        table.setItems(filtered);
        table.setPlaceholder(new Label("Nenhuma operação registrada ainda."));
        table.setRowFactory(tv -> {
            TableRow<ActivityLogEntry> row = new TableRow<>();
            row.itemProperty().addListener((obs, old, value) -> {
                row.setStyle(value != null && !value.isSuccess() ? "-fx-text-fill: -gp-danger;" : "");
            });
            return row;
        });

        root.setTop(header);
        root.setCenter(table);
        root.getStyleClass().add("activity-pane");
        applyFilter();
    }

    public Node getContent() {
        return root;
    }

    /** Foca o filtro quando a aba é selecionada pelo atalho Ctrl + F. */
    public void focusFilter() {
        filterField.requestFocus();
    }

    public void refresh() {
        Async.call(() -> context.getActivityService().recent(400), list -> {
            entries.setAll(list);
            if (entries.isEmpty()) {
                table.setPlaceholder(new Label("Nenhuma operação registrada ainda."));
            }
        }, error -> UiUtils.error("Atividade", error.getMessage()));
    }

    private void applyFilter() {
        String query = normalize(filterField.getText());
        filtered.setPredicate(entry -> {
            if (query.isEmpty()) {
                return true;
            }
            return normalize(entry.getRepositoryName()).contains(query)
                    || normalize(entry.getOperation()).contains(query)
                    || normalize(entry.getMessage()).contains(query);
        });
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String plain = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD);
        return plain.replaceAll("\\p{InCombiningDiacriticalMarks}+", "").toLowerCase();
    }

    private static String singleLine(String value) {
        if (value == null) {
            return "";
        }
        String text = value.replace('\r', ' ').replace('\n', ' ').trim();
        return text.length() > 180 ? text.substring(0, 180) + "..." : text;
    }
}
