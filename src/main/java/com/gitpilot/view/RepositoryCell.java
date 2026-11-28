package com.gitpilot.view;

import com.gitpilot.model.RepositoryInfo;
import com.gitpilot.util.UiUtils;

import javafx.scene.control.ListCell;
import javafx.scene.layout.VBox;
import javafx.scene.control.Label;

/**
 * Celula de lista que exibe nome e caminho do repositório.
 */
public class RepositoryCell extends ListCell<RepositoryInfo> {

    private final VBox box = new VBox(2);
    private final Label nameLabel = new Label();
    private final Label pathLabel = new Label();

    public RepositoryCell() {
        nameLabel.getStyleClass().add("repo-cell-name");
        pathLabel.getStyleClass().add("repo-cell-path");
        box.getChildren().addAll(nameLabel, pathLabel);
        UiUtils.setTooltip(this, "");
    }

    @Override
    protected void updateItem(RepositoryInfo item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
            setGraphic(null);
            setText(null);
            return;
        }
        nameLabel.setText(item.getName());
        pathLabel.setText(item.getPath());
        if (getTooltip() != null) {
            getTooltip().setText(item.getPath());
        }
        setGraphic(box);
        setText(null);
    }
}
