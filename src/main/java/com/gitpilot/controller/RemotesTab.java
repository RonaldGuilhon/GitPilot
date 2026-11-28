package com.gitpilot.controller;

import com.gitpilot.model.RemoteInfo;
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
 * Aba de gerenciamento de repositórios remotos.
 */
public class RemotesTab {

    private final AppContext context;
    private final WorkspaceService workspace;

    private final BorderPane root = new BorderPane();
    private final TableView<RemoteInfo> table = new TableView<>();

    public RemotesTab(AppContext context, WorkspaceService workspace) {
        this.context = context;
        this.workspace = workspace;

        table.setItems(workspace.remotes());
        table.setPlaceholder(new Label("Nenhum remote configurado."));

        TableColumn<RemoteInfo, String> nameCol = new TableColumn<>("Remote");
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getName()));
        nameCol.setPrefWidth(140);

        TableColumn<RemoteInfo, String> fetchCol = new TableColumn<>("URL (fetch)");
        fetchCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getFetchUrl()));
        fetchCol.setPrefWidth(420);

        TableColumn<RemoteInfo, String> pushCol = new TableColumn<>("URL (push)");
        pushCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getPushUrl()));
        pushCol.setPrefWidth(320);

        table.getColumns().add(nameCol);
        table.getColumns().add(fetchCol);
        table.getColumns().add(pushCol);

        Button add = new Button("Adicionar remote");
        UiUtils.tooltip(add,
                "Cadastra um novo repositório remoto com nome e URL (por exemplo, origin).");
        add.setOnAction(e -> addRemote());
        Button edit = new Button("Editar URL");
        UiUtils.tooltip(edit,
                "Altera a URL de fetch/push do remote selecionado.");
        edit.setOnAction(e -> editRemote());
        Button remove = new Button("Remover");
        remove.getStyleClass().add("danger-button");
        UiUtils.tooltip(remove,
                "Remove a configuração do remote selecionado. Não apaga nada do repositório remoto.");
        remove.setOnAction(e -> removeRemote());
        Button refresh = new Button("Atualizar");
        UiUtils.tooltip(refresh, "Recarrega a lista de remotes do repositório.");
        refresh.setOnAction(e -> workspace.refreshAll());

        HBox toolbar = new HBox(8, add, edit, remove, refresh);
        toolbar.setPadding(new Insets(10, 12, 10, 12));
        toolbar.setAlignment(Pos.CENTER_LEFT);

        root.setTop(toolbar);
        root.setCenter(table);
        root.getStyleClass().add("remotes-pane");
    }

    public Node getContent() {
        return root;
    }

    private void addRemote() {
        File dir = dir();
        if (dir == null) {
            UiUtils.warn("Adicionar remote", "Nenhum repositório aberto.");
            return;
        }
        Map<String, String> initial = new LinkedHashMap<>();
        initial.put("Nome", "origin");
        initial.put("URL", "");
        Optional<Map<String, String>> result = FormDialog.show("Adicionar remote",
                "Configurar um repositório remoto", initial);
        if (!result.isPresent()) {
            return;
        }
        String name = result.get().get("Nome");
        String url = result.get().get("URL");
        if (name.isEmpty() || url.isEmpty()) {
            UiUtils.warn("Adicionar remote", "Informe nome e URL.");
            return;
        }
        workspace.runOperation("Adicao de remote",
                () -> context.getGitService().addRemote(dir, name, url));
    }

    private void editRemote() {
        File dir = dir();
        RemoteInfo selected = table.getSelectionModel().getSelectedItem();
        if (dir == null || selected == null) {
            UiUtils.warn("Editar remote", "Selecione um remote.");
            return;
        }
        Map<String, String> initial = new LinkedHashMap<>();
        initial.put("URL", selected.getFetchUrl());
        Optional<Map<String, String>> result = FormDialog.show("Editar URL do remote",
                "Remote: " + selected.getName(), initial);
        if (!result.isPresent()) {
            return;
        }
        String url = result.get().get("URL");
        if (url.isEmpty()) {
            return;
        }
        workspace.runOperation("Alteração de URL do remote",
                () -> context.getGitService().setRemoteUrl(dir, selected.getName(), url));
    }

    private void removeRemote() {
        File dir = dir();
        RemoteInfo selected = table.getSelectionModel().getSelectedItem();
        if (dir == null || selected == null) {
            UiUtils.warn("Remover remote", "Selecione um remote.");
            return;
        }
        if (context.getSettings().isConfirmDestructive()
                && !UiUtils.confirm("Remover remote",
                "Remover a configuração do remote '" + selected.getName() + "'?")) {
            return;
        }
        workspace.runOperation("Remocao de remote",
                () -> context.getGitService().removeRemote(dir, selected.getName()));
    }

    private File dir() {
        return workspace.getCurrentRepository() == null ? null
                : workspace.getCurrentRepository().getDirectory();
    }
}
