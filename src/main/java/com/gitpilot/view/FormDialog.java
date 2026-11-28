package com.gitpilot.view;

import com.gitpilot.util.UiUtils;

import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Dialogo generico de formulario com campos rotulados.
 */
public final class FormDialog {

    private FormDialog() {
    }

    public static Optional<Map<String, String>> show(String title, String header, Map<String, String> initial) {
        Dialog<Map<String, String>> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(header);

        ButtonType confirm = new ButtonType("Confirmar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(confirm, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new javafx.geometry.Insets(16));

        Map<String, TextField> fields = new LinkedHashMap<>();
        int row = 0;
        for (Map.Entry<String, String> entry : initial.entrySet()) {
            TextField field = new TextField(entry.getValue() == null ? "" : entry.getValue());
            field.setPrefWidth(380);
            fields.put(entry.getKey(), field);
            grid.add(new Label(entry.getKey()), 0, row);
            grid.add(field, 1, row);
            row++;
        }
        dialog.getDialogPane().setContent(grid);
        UiUtils.applyStyleTo(dialog);
        dialog.setOnShown(e -> {
            UiUtils.tooltip(dialog.getDialogPane(), confirm, "Confirma os valores informados.");
            UiUtils.tooltip(dialog.getDialogPane(), ButtonType.CANCEL, "Cancela a operação.");
        });

        javafx.application.Platform.runLater(() -> {
            if (!fields.isEmpty()) {
                fields.values().iterator().next().requestFocus();
            }
        });

        dialog.setResultConverter(button -> {
            if (button == confirm) {
                Map<String, String> result = new LinkedHashMap<>();
                for (Map.Entry<String, TextField> entry : fields.entrySet()) {
                    result.put(entry.getKey(), entry.getValue().getText().trim());
                }
                return result;
            }
            return null;
        });

        return dialog.showAndWait();
    }
}
