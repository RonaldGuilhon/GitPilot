package com.gitpilot.view;

import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;

/**
 * Visualizador de diff com coloracao por tipo de linha.
 */
public class DiffView extends ScrollPane {

    private final VBox lines = new VBox();

    public DiffView() {
        lines.getStyleClass().add("diff-content");
        setContent(lines);
        setFitToWidth(false);
        getStyleClass().add("diff-view");
        setHbarPolicy(ScrollBarPolicy.AS_NEEDED);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);
    }

    public void setDiff(String diffText) {
        lines.getChildren().clear();
        if (diffText == null || diffText.trim().isEmpty()) {
            return;
        }
        String normalized = diffText.replace("\r\n", "\n");
        for (String line : normalized.split("\n", -1)) {
            lines.getChildren().add(createLine(line));
        }
    }

    public void clear() {
        lines.getChildren().clear();
    }

    private Text createLine(String line) {
        Text text = new Text(line.isEmpty() ? " " : line);
        text.getStyleClass().add("diff-line");
        text.getStyleClass().add(styleClassFor(line));
        return text;
    }

    private String styleClassFor(String line) {
        if (line.startsWith("+++") || line.startsWith("---")) {
            return "diff-file";
        }
        if (line.startsWith("diff ") || line.startsWith("index ")
                || line.startsWith("new file") || line.startsWith("deleted file")
                || line.startsWith("similarity") || line.startsWith("rename ")
                || line.startsWith("old mode") || line.startsWith("new mode")) {
            return "diff-meta";
        }
        if (line.startsWith("@@")) {
            return "diff-hunk";
        }
        if (line.startsWith("+")) {
            return "diff-add";
        }
        if (line.startsWith("-")) {
            return "diff-del";
        }
        return "diff-ctx";
    }
}
