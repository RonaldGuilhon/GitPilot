package com.gitpilot.view;

import com.gitpilot.model.BranchPattern;
import com.gitpilot.model.BranchType;
import com.gitpilot.util.PopupFixer;
import com.gitpilot.util.UiUtils;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Optional;

/**
 * Diálogo que monta a branch no padrão configurado pelo usuário:
 * desenvolvedor/tipo/descricao ou tipo/descricao.
 */
public final class BranchDialog {

    private BranchDialog() {
    }

    /** Resultado da criação guiada de branch. */
    public static final class Result {
        private final String name;
        private final String developer;
        private final BranchType type;
        private final boolean checkout;

        private Result(String name, String developer, BranchType type, boolean checkout) {
            this.name = name;
            this.developer = developer;
            this.type = type;
            this.checkout = checkout;
        }

        public String getName() {
            return name;
        }

        public String getDeveloper() {
            return developer;
        }

        public BranchType getType() {
            return type;
        }

        public boolean isCheckout() {
            return checkout;
        }
    }

    public static Optional<Result> show(Window owner, String defaultDeveloper) {
        return show(owner, defaultDeveloper, BranchPattern.DEVELOPER_TYPE_DESCRIPTION);
    }

    public static Optional<Result> show(Window owner, String defaultDeveloper, BranchPattern pattern) {
        final BranchPattern effective = pattern == null
                ? BranchPattern.DEVELOPER_TYPE_DESCRIPTION : pattern;

        Dialog<Result> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Nova branch");
        dialog.setHeaderText("Padrão configurado: " + effective.getConvention() + ". "
                + "O nome é montado e validado automaticamente.");

        ButtonType create = new ButtonType("Criar branch", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(create, ButtonType.CANCEL);

        TextField developerField = new TextField(BranchType.slugify(defaultDeveloper));
        developerField.setPromptText("Ex.: rsimplicio");
        UiUtils.tooltip(developerField,
                "Responsável pela branch, preenchido com seu nome do Git. "
                        + "Use o mesmo usuário do Gitea (ex.: rsimplicio).");

        ComboBox<BranchType> typeBox = new ComboBox<>();
        PopupFixer.watchComboBox(typeBox);
        typeBox.getItems().addAll(BranchType.creatable());
        typeBox.getSelectionModel().select(BranchType.FEAT);
        typeBox.setMaxWidth(Double.MAX_VALUE);
        typeBox.setCellFactory(lv -> new BranchTypeCell());
        typeBox.setButtonCell(new BranchTypeCell());
        UiUtils.tooltip(typeBox,
                "Natureza da alteração: feat, fix, hotfix, refactor, test, docs, chore, perf, style ou release.");

        TextField descriptionField = new TextField();
        descriptionField.setPromptText(effective.usesDeveloper()
                ? "Ex.: relatorio-rejeito-mensal-attrition" : "Ex.: consulta-etiqueta");
        UiUtils.tooltip(descriptionField,
                "Objetivo da branch. Use palavras separadas por hífens, sem espaços "
                        + "nem caracteres especiais. Acentos são convertidos automaticamente.");

        CheckBox checkoutBox = new CheckBox("Alternar para a branch após criar");
        checkoutBox.setSelected(true);
        UiUtils.tooltip(checkoutBox,
                "Se marcado, a nova branch se torna a branch ativa do repositório.");

        Label previewCaption = new Label("Nome que será criado:");
        previewCaption.getStyleClass().add("hint-label");
        Label preview = new Label();
        preview.getStyleClass().add("branch-preview");
        preview.setWrapText(true);

        Label validation = new Label();
        validation.setWrapText(true);

        Label convention = new Label("Exemplo: " + effective.getExample() + "\n"
                + "main e develop são branches permanentes e não usam esse prefixo.");
        convention.getStyleClass().add("hint-label");
        convention.setWrapText(true);

        preview.textProperty().bind(Bindings.createStringBinding(
                () -> BranchType.buildName(developerField.getText(),
                        typeBox.getValue(), descriptionField.getText(), effective),
                developerField.textProperty(), typeBox.valueProperty(), descriptionField.textProperty()));

        BooleanBinding valid = Bindings.createBooleanBinding(
                () -> BranchType.isValid(preview.getText(), effective), preview.textProperty());

        validation.textProperty().bind(Bindings.createStringBinding(() -> {
            if (valid.get()) {
                return "Padrão válido: " + effective.getConvention() + ".";
            }
            if (effective.usesDeveloper() && BranchType.slugify(developerField.getText()).isEmpty()) {
                return "Informe o desenvolvedor (ex.: rsimplicio).";
            }
            if (BranchType.slugify(descriptionField.getText()).isEmpty()) {
                return "Informe a descrição (ex.: consulta-etiqueta).";
            }
            return "Nome fora do padrão. Use letras minúsculas, números, hífens e barras.";
        }, valid, developerField.textProperty(), descriptionField.textProperty()));
        validation.styleProperty().bind(Bindings.createStringBinding(
                () -> valid.get() ? "-fx-text-fill: #4caf50;" : "-fx-text-fill: #f2545b;", valid));

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(18));
        int row = 0;
        if (effective.usesDeveloper()) {
            grid.add(new Label("Desenvolvedor:"), 0, row);
            grid.add(developerField, 1, row++);
        }
        grid.add(new Label("Tipo:"), 0, row);
        grid.add(typeBox, 1, row++);
        grid.add(new Label("Descrição:"), 0, row);
        grid.add(descriptionField, 1, row++);
        grid.add(checkoutBox, 1, row++);
        grid.add(previewCaption, 0, row);
        grid.add(preview, 1, row++);
        grid.add(new Label("Validação:"), 0, row);
        grid.add(validation, 1, row++);
        grid.add(convention, 1, row);

        VBox content = new VBox(grid);
        if (!effective.usesDeveloper()) {
            Label note = new Label("Neste padrão o nome começa pelo tipo; "
                    + "o usuário/desenvolvedor não é usado.");
            note.getStyleClass().add("hint-label");
            note.setWrapText(true);
            VBox.setMargin(note, new Insets(0, 18, 12, 18));
            content.getChildren().add(note);
        }
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setMinWidth(620);
        UiUtils.applyStyleTo(dialog);

        dialog.setOnShown(e -> {
            Button button = (Button) dialog.getDialogPane().lookupButton(create);
            if (button != null) {
                button.disableProperty().bind(valid.not());
                UiUtils.tooltip(button, "Cria a branch com o nome validado mostrado na prévia.");
            }
            UiUtils.tooltip(dialog.getDialogPane(), ButtonType.CANCEL, "Cancela a criação da branch.");
            descriptionField.requestFocus();
        });

        dialog.setResultConverter(button -> {
            if (button == create && valid.get()) {
                return new Result(preview.getText(), BranchType.slugify(developerField.getText()),
                        typeBox.getValue(), checkoutBox.isSelected());
            }
            return null;
        });

        Platform.runLater(descriptionField::requestFocus);
        return dialog.showAndWait();
    }

    /** Célula que mostra o prefixo e a finalidade de cada tipo. */
    private static final class BranchTypeCell extends ListCell<BranchType> {
        @Override
        protected void updateItem(BranchType item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setStyle("");
                setTooltip(null);
                return;
            }
            setText(item.getPrefix() + "  —  " + item.getLabel());
            setStyle("-fx-text-fill: " + item.getColor() + ";");
            UiUtils.setTooltip(this, item.getDescription());
        }
    }
}
