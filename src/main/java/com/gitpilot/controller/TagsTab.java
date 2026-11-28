package com.gitpilot.controller;

import com.gitpilot.model.TagInfo;
import com.gitpilot.service.AppContext;
import com.gitpilot.service.WorkspaceService;
import com.gitpilot.util.UiUtils;
import com.gitpilot.view.FormDialog;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Aba de gerenciamento de tags.
 */
public class TagsTab {

    private final AppContext context;
    private final WorkspaceService workspace;

    private final BorderPane root = new BorderPane();
    private final TableView<TagInfo> table = new TableView<>();

    public TagsTab(AppContext context, WorkspaceService workspace) {
        this.context = context;
        this.workspace = workspace;

        table.setItems(workspace.tags());
        table.setPlaceholder(new Label("Nenhuma tag encontrada."));

        TableColumn<TagInfo, String> nameCol = new TableColumn<>("Tag");
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getName()));
        nameCol.setPrefWidth(220);

        TableColumn<TagInfo, String> typeCol = new TableColumn<>("Tipo");
        typeCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().isAnnotated() ? "Anotada" : "Leve"));
        typeCol.setPrefWidth(100);

        TableColumn<TagInfo, String> hashCol = new TableColumn<>("Commit");
        hashCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTargetHash()));
        hashCol.setPrefWidth(120);

        TableColumn<TagInfo, String> subjectCol = new TableColumn<>("Assunto");
        subjectCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getSubject()));
        subjectCol.setPrefWidth(400);

        table.getColumns().add(nameCol);
        table.getColumns().add(typeCol);
        table.getColumns().add(hashCol);
        table.getColumns().add(subjectCol);

        Button create = new Button("Nova tag");
        UiUtils.tooltip(create,
                "Cria uma tag no commit atual (ou em um commit informado). "
                        + "Com mensagem, a tag é anotada; sem mensagem, é leve.");
        create.setOnAction(e -> createTag());
        Button checkout = new Button("Checkout");
        UiUtils.tooltip(checkout,
                "Coloca o repositório no commit da tag selecionada (HEAD destacado).");
        checkout.setOnAction(e -> checkoutTag());
        Button delete = new Button("Excluir");
        delete.getStyleClass().add("danger-button");
        UiUtils.tooltip(delete, "Remove a tag selecionada do repositório.");
        delete.setOnAction(e -> deleteTag());
        Button refresh = new Button("Atualizar");
        UiUtils.tooltip(refresh, "Recarrega a lista de tags do repositório.");
        refresh.setOnAction(e -> workspace.refreshAll());

        HBox toolbar = new HBox(8, create, checkout, delete, refresh);
        toolbar.setPadding(new Insets(10, 12, 10, 12));
        toolbar.setAlignment(Pos.CENTER_LEFT);

        root.setTop(toolbar);
        root.setCenter(table);
        root.getStyleClass().add("tags-pane");
    }

    public Node getContent() {
        return root;
    }

    private void createTag() {
        File dir = dir();
        if (dir == null) {
            UiUtils.warn("Nova tag", "Nenhum repositório aberto.");
            return;
        }
        Map<String, String> initial = new LinkedHashMap<>();
        initial.put("Nome da tag", "");
        initial.put("Mensagem (opcional, cria tag anotada)", "");
        initial.put("Commit de referencia (vazio = HEAD)", "");
        Optional<Map<String, String>> result = FormDialog.show("Nova tag",
                "Criar uma nova tag no repositório", initial);
        if (!result.isPresent()) {
            return;
        }
        String name = result.get().get("Nome da tag");
        if (name.isEmpty()) {
            UiUtils.warn("Nova tag", "Informe o nome da tag.");
            return;
        }
        String message = result.get().get("Mensagem (opcional, cria tag anotada)");
        String ref = result.get().get("Commit de referencia (vazio = HEAD)");
        workspace.runOperation("Criação de tag",
                () -> context.getGitService().createTag(dir, name, message, ref));
    }

    private void checkoutTag() {
        File dir = dir();
        TagInfo selected = table.getSelectionModel().getSelectedItem();
        if (dir == null || selected == null) {
            UiUtils.warn("Checkout de tag", "Selecione uma tag.");
            return;
        }
        if (!UiUtils.confirm("Checkout de tag",
                "Fazer checkout da tag '" + selected.getName() + "'?\n"
                        + "O repositório ficara em estado 'HEAD destacado'.")) {
            return;
        }
        workspace.runOperation("Checkout de tag",
                () -> context.getGitService().checkout(dir, selected.getName()));
    }

    private void deleteTag() {
        File dir = dir();
        TagInfo selected = table.getSelectionModel().getSelectedItem();
        if (dir == null || selected == null) {
            UiUtils.warn("Excluir tag", "Selecione uma tag.");
            return;
        }
        if (context.getSettings().isConfirmDestructive()
                && !UiUtils.confirm("Excluir tag",
                "Excluir a tag '" + selected.getName() + "'?")) {
            return;
        }
        workspace.runOperation("Exclusão de tag",
                () -> context.getGitService().deleteTag(dir, selected.getName()));
    }

    private File dir() {
        return workspace.getCurrentRepository() == null ? null
                : workspace.getCurrentRepository().getDirectory();
    }
}
