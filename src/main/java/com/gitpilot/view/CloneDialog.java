package com.gitpilot.view;

import com.gitpilot.util.UiUtils;

import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.DirectoryChooser;
import javafx.stage.Window;

import java.io.File;
import java.util.Optional;

/**
 * Diálogo de clone com escolha da pasta de destino.
 */
public final class CloneDialog {

    private CloneDialog() {
    }

    /** Resultado confirmado: URL remota e pasta onde o repositório será criado. */
    public static final class Result {
        private final String url;
        private final File target;

        private Result(String url, File target) {
            this.url = url;
            this.target = target;
        }

        public String getUrl() {
            return url;
        }

        public File getTarget() {
            return target;
        }
    }

    public static Optional<Result> show(Window owner, String defaultProjectsDir) {
        Dialog<Result> dialog = new Dialog<>();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle("Clonar repositório");
        dialog.setHeaderText("Clonar um repositório remoto para o disco local");

        ButtonType clone = new ButtonType("Clonar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(clone, ButtonType.CANCEL);

        TextField urlField = new TextField();
        urlField.setPrefWidth(420);
        urlField.setPromptText("https://gitea/empresa/projeto.git");

        TextField targetField = new TextField(nullToEmpty(defaultProjectsDir));
        targetField.setPrefWidth(340);
        targetField.setPromptText("Pasta onde o repositório será criado");

        Button chooseButton = new Button("Escolher...");
        chooseButton.setMinWidth(100);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        grid.add(new Label("URL do repositório:"), 0, 0);
        grid.add(urlField, 1, 0, 2, 1);
        grid.add(new Label("Pasta de destino:"), 0, 1);
        grid.add(targetField, 1, 1);
        grid.add(chooseButton, 2, 1);

        Label hint = new Label("O Git criará o repositório na pasta informada. "
                + "Ela deve estar vazia ou ainda não existir.");
        hint.getStyleClass().add("hint-label");
        hint.setWrapText(true);
        hint.setMaxWidth(520);
        grid.add(hint, 1, 2, 2, 1);

        dialog.getDialogPane().setContent(grid);
        UiUtils.applyStyleTo(dialog);

        // Sugere um subdiretório com o nome do projeto ao digitar a URL.
        final String[] suggested = {nullToEmpty(defaultProjectsDir)};
        final boolean[] autoTarget = {true};
        urlField.textProperty().addListener((obs, oldUrl, url) -> {
            if (!autoTarget[0]) {
                return;
            }
            String name = repositoryName(url);
            if (name.isEmpty()) {
                return;
            }
            String base = nullToEmpty(defaultProjectsDir);
            String candidate = base.isEmpty() ? name : new File(base, name).getPath();
            String current = targetField.getText().trim();
            if (current.isEmpty() || current.equals(suggested[0]) || current.equals(base)) {
                suggested[0] = candidate;
                targetField.setText(candidate);
            }
        });
        targetField.textProperty().addListener((obs, oldValue, value) -> {
            if (!value.equals(suggested[0])) {
                autoTarget[0] = false;
            }
        });

        chooseButton.setOnAction(e -> {
            Window chooserOwner = owner != null ? owner : dialog.getDialogPane().getScene().getWindow();
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Pasta de destino do clone");
            File initial = new File(targetField.getText().trim());
            if (!initial.isDirectory()) {
                initial = initial.getParentFile();
            }
            if (initial != null && initial.isDirectory()) {
                chooser.setInitialDirectory(initial);
            } else {
                File fallback = new File(nullToEmpty(defaultProjectsDir));
                if (fallback.isDirectory()) {
                    chooser.setInitialDirectory(fallback);
                }
            }
            File chosen = chooser.showDialog(chooserOwner);
            if (chosen != null) {
                targetField.setText(chosen.getAbsolutePath());
                autoTarget[0] = false;
            }
        });

        dialog.setOnShown(e -> {
            Node confirmButton = dialog.getDialogPane().lookupButton(clone);
            if (confirmButton != null) {
                confirmButton.disableProperty().bind(Bindings.createBooleanBinding(
                        () -> urlField.getText().trim().isEmpty()
                                || targetField.getText().trim().isEmpty(),
                        urlField.textProperty(), targetField.textProperty()));
            }
            UiUtils.setTooltip(urlField, "Endereço HTTP/SSH do repositório remoto.");
            UiUtils.setTooltip(targetField,
                    "Pasta onde o repositório será criado. Use o botão 'Escolher...' "
                            + "para selecionar no disco.");
            UiUtils.setTooltip(chooseButton, "Abrir o seletor de pastas do Windows.");
            UiUtils.tooltip(dialog.getDialogPane(), clone, "Iniciar o clone na pasta informada.");
            UiUtils.tooltip(dialog.getDialogPane(), ButtonType.CANCEL, "Cancelar sem clonar.");
        });

        dialog.setResultConverter(button -> {
            if (button == clone) {
                String url = urlField.getText().trim();
                String target = targetField.getText().trim();
                if (url.isEmpty() || target.isEmpty()) {
                    return null;
                }
                return new Result(url, new File(target));
            }
            return null;
        });

        javafx.application.Platform.runLater(urlField::requestFocus);
        return dialog.showAndWait();
    }

    private static String repositoryName(String url) {
        if (url == null) {
            return "";
        }
        String value = url.trim();
        int query = value.indexOf('?');
        if (query >= 0) {
            value = value.substring(0, query);
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        int slash = value.lastIndexOf('/');
        if (slash >= 0) {
            value = value.substring(slash + 1);
        } else {
            int colon = value.lastIndexOf(':');
            if (colon >= 0) {
                value = value.substring(colon + 1);
            }
        }
        if (value.endsWith(".git")) {
            value = value.substring(0, value.length() - 4);
        }
        return value.replaceAll("[^a-zA-Z0-9._-]", "-");
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
