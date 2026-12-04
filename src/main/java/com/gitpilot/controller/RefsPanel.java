package com.gitpilot.controller;

import com.gitpilot.model.BranchInfo;
import com.gitpilot.model.BranchType;
import com.gitpilot.model.TagInfo;
import com.gitpilot.service.WorkspaceService;
import com.gitpilot.util.PopupFixer;
import com.gitpilot.util.UiUtils;

import javafx.collections.ListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.function.Consumer;

/**
 * Painel de referências do espaço de trabalho, com LOCAL, REMOTE e TAGS
 * lado a lado. Um duplo clique alterna para a branch escolhida.
 */
public class RefsPanel {

    private final WorkspaceService workspace;
    private final Consumer<BranchInfo> onCheckout;
    private final Consumer<BranchInfo> onMerge;
    private final Runnable onCreateBranch;

    private final VBox root = new VBox(6);
    private final ListView<BranchInfo> localList = new ListView<>();
    private final ListView<BranchInfo> remoteList = new ListView<>();
    private final ListView<TagInfo> tagList = new ListView<>();
    private final FilteredList<BranchInfo> localBranches;
    private final FilteredList<BranchInfo> remoteBranches;

    public RefsPanel(WorkspaceService workspace, Consumer<BranchInfo> onCheckout,
                     Consumer<BranchInfo> onMerge, Runnable onCreateBranch) {
        this.workspace = workspace;
        this.onCheckout = onCheckout;
        this.onMerge = onMerge;
        this.onCreateBranch = onCreateBranch;

        localBranches = new FilteredList<>(workspace.branches(), b -> !b.isRemote());
        remoteBranches = new FilteredList<>(workspace.branches(), BranchInfo::isRemote);

        configureBranchList(localList, localBranches, "Nenhuma branch local.");
        configureBranchList(remoteList, remoteBranches, "Nenhuma branch remota.");
        configureTagList();

        localList.setPrefHeight(220);
        remoteList.setPrefHeight(110);
        tagList.setPrefHeight(110);

        TitledPane local = section(localList);
        TitledPane remote = section(remoteList);
        TitledPane tags = section(tagList);

        SplitPane sections = new SplitPane(local, remote, tags);
        sections.setDividerPositions(0.38, 0.72);
        sections.getStyleClass().addAll("refs-split", "workspace-split");
        VBox.setVgrow(sections, Priority.ALWAYS);

        Label heading = new Label("REFERÊNCIAS");
        heading.getStyleClass().add("refs-heading");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button newBranch = new Button("+");
        newBranch.getStyleClass().add("refs-refresh");
        UiUtils.tooltip(newBranch, "Nova branch guiada (Ctrl + N)");
        newBranch.setOnAction(e -> onCreateBranch.run());
        Button refresh = new Button("↻");
        refresh.getStyleClass().add("refs-refresh");
        UiUtils.tooltip(refresh, "Atualizar branches, tags e histórico (F5)");
        refresh.setOnAction(e -> workspace.refreshAll());
        HBox header = new HBox(6, heading, spacer, newBranch, refresh);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(2, 2, 6, 4));

        root.getChildren().addAll(header, sections);
        root.getStyleClass().add("refs-panel");
        root.setMinWidth(520);
        root.setPrefWidth(760);
        root.setPadding(new Insets(10, 8, 10, 8));

        workspace.branches().addListener((ListChangeListener<BranchInfo>) c ->
                updateCounts(local, remote, tags));
        workspace.tags().addListener((ListChangeListener<TagInfo>) c ->
                updateCounts(local, remote, tags));
        updateCounts(local, remote, tags);
    }

    public Region getContent() {
        return root;
    }

    private TitledPane section(ListView<?> list) {
        TitledPane pane = new TitledPane("", list);
        pane.getStyleClass().add("refs-section");
        pane.setExpanded(true);
        pane.setAnimated(false);
        pane.setCollapsible(true);
        pane.setMaxHeight(Double.MAX_VALUE);
        list.setMaxWidth(Double.MAX_VALUE);
        list.setMaxHeight(Double.MAX_VALUE);
        list.getStyleClass().add("refs-list");
        return pane;
    }

    private void updateCounts(TitledPane local, TitledPane remote, TitledPane tags) {
        local.setText("LOCAL  " + localBranches.size());
        remote.setText("REMOTE  " + remoteBranches.size());
        tags.setText("TAGS  " + workspace.tags().size());
    }

    private void configureBranchList(ListView<BranchInfo> list,
                                     FilteredList<BranchInfo> items,
                                     String placeholder) {
        list.setItems(items);
        list.setPlaceholder(new Label(placeholder));
        list.setMinHeight(60);
        list.setCellFactory(lv -> new BranchRefCell());
        list.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                BranchInfo selected = list.getSelectionModel().getSelectedItem();
                if (selected != null && !selected.isCurrent()) {
                    onCheckout.accept(selected);
                }
            }
        });
        UiUtils.setTooltip(list,
                "Duplo clique alterna para a branch. Clique com o botão direito para mais opções.");

        MenuItem checkout = new MenuItem("Fazer checkout");
        checkout.setOnAction(e -> {
            BranchInfo selected = list.getSelectionModel().getSelectedItem();
            if (selected != null) {
                onCheckout.accept(selected);
            }
        });
        MenuItem merge = new MenuItem("Merge na atual");
        merge.setOnAction(e -> {
            BranchInfo selected = list.getSelectionModel().getSelectedItem();
            if (selected != null) {
                onMerge.accept(selected);
            }
        });
        MenuItem copy = new MenuItem("Copiar nome");
        copy.setOnAction(e -> {
            BranchInfo selected = list.getSelectionModel().getSelectedItem();
            copyToClipboard(selected == null ? "" : selected.getName());
        });

        ContextMenu menu = new ContextMenu(checkout, merge, copy);
        menu.setOnShowing(e -> {
            BranchInfo selected = list.getSelectionModel().getSelectedItem();
            checkout.setDisable(selected == null || selected.isCurrent());
            merge.setDisable(selected == null || selected.isCurrent());
        });
        list.setContextMenu(menu);
        PopupFixer.watch(menu);
    }

    private void configureTagList() {
        tagList.setItems(workspace.tags());
        tagList.setPlaceholder(new Label("Nenhuma tag."));
        tagList.setMinHeight(60);
        tagList.setCellFactory(lv -> new TagRefCell());
        UiUtils.setTooltip(tagList,
                "Tags do repositório. Clique com o botão direito para copiar o nome ou o commit.");

        MenuItem copyName = new MenuItem("Copiar nome");
        copyName.setOnAction(e -> {
            TagInfo selected = tagList.getSelectionModel().getSelectedItem();
            copyToClipboard(selected == null ? "" : selected.getName());
        });
        MenuItem copyHash = new MenuItem("Copiar hash do commit");
        copyHash.setOnAction(e -> {
            TagInfo selected = tagList.getSelectionModel().getSelectedItem();
            copyToClipboard(selected == null ? "" : selected.getTargetHash());
        });

        ContextMenu menu = new ContextMenu(copyName, copyHash);
        tagList.setContextMenu(menu);
        PopupFixer.watch(menu);
    }

    private static void copyToClipboard(String value) {
        if (value == null || value.isEmpty()) {
            return;
        }
        ClipboardContent content = new ClipboardContent();
        content.putString(value);
        Clipboard.getSystemClipboard().setContent(content);
    }

    private static String shortHash(String hash) {
        if (hash == null || hash.isEmpty()) {
            return "";
        }
        return hash.length() > 7 ? hash.substring(0, 7) : hash;
    }

    /** Célula de branch: ponto colorido pelo tipo, nome e indicação da branch atual. */
    private static final class BranchRefCell extends ListCell<BranchInfo> {
        @Override
        protected void updateItem(BranchInfo item, boolean empty) {
            super.updateItem(item, empty);
            getStyleClass().remove("ref-current");
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setTooltip(null);
                return;
            }

            BranchType type = BranchType.fromName(item.getName());
            Circle dot = new Circle(4);
            try {
                dot.setFill(Color.web(type.getColor()));
            } catch (RuntimeException e) {
                dot.setFill(Color.GRAY);
            }

            Label name = new Label(item.getName() + (item.isCurrent() ? "  ✓" : ""));
            name.getStyleClass().add("ref-name");
            HBox box = new HBox(7, dot, name);
            box.setAlignment(Pos.CENTER_LEFT);

            setText(null);
            setGraphic(box);
            if (item.isCurrent()) {
                getStyleClass().add("ref-current");
                name.getStyleClass().add("ref-name-current");
            }

            StringBuilder tip = new StringBuilder(item.isRemote()
                    ? "Branch remota: " : "Branch local: ").append(item.getName());
            if (item.isCurrent()) {
                tip.append("\nBranch atual");
            }
            if (item.getLastCommitSubject() != null && !item.getLastCommitSubject().isEmpty()) {
                tip.append("\nÚltimo commit: ").append(item.getLastCommitSubject());
            }
            setTooltip(new Tooltip(tip.toString()));
        }
    }

    /** Célula de tag: nome em destaque e hash abreviado do commit. */
    private static final class TagRefCell extends ListCell<TagInfo> {
        @Override
        protected void updateItem(TagInfo item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setTooltip(null);
                return;
            }

            Label name = new Label(item.getName());
            name.getStyleClass().add("ref-name");
            Label hash = new Label(shortHash(item.getTargetHash()));
            hash.getStyleClass().add("ref-hash");
            HBox box = new HBox(7, name, hash);
            box.setAlignment(Pos.CENTER_LEFT);

            setText(null);
            setGraphic(box);
            setTooltip(new Tooltip(item.getName()
                    + (item.isAnnotated() ? " (tag anotada)" : " (tag leve)")
                    + (item.getTargetHash().isEmpty() ? "" : "\nCommit: " + item.getTargetHash())));
        }
    }
}
