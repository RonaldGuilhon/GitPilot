package com.gitpilot.view;

import com.gitpilot.model.BranchType;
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
 * Diálogo que monta o nome da branch a partir do tipo, chamado e descrição.
 */
public final class BranchDialog {

    private BranchDialog() {
    }

    /** Resultado da criação guiada de branch. */
    public static final class Result {
        private final String name;
        private final boolean checkout;

        private Result(String name, boolean checkout) {
            this.name = name;
            this.checkout = checkout;
        }

        public String getName() {
            return name;
        }

        public boolean isCheckout() {
            return checkout;
        }
    }

    public static Optional<Result> show(Window owner) {
        Dialog<Result> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Nova branch");
        dialog.setHeaderText("Escolha o tipo e descreva a tarefa. O nome será montado automaticamente.");

        ButtonType create = new ButtonType("Criar branch", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(create, ButtonType.CANCEL);

        ComboBox<BranchType> typeBox = new ComboBox<>();
        typeBox.getItems().addAll(BranchType.values());
        typeBox.getSelectionModel().select(BranchType.FEATURE);
        typeBox.setMaxWidth(Double.MAX_VALUE);
        typeBox.setCellFactory(lv -> new BranchTypeCell());
        typeBox.setButtonCell(new BranchTypeCell());
        UiUtils.tooltip(typeBox,
                "Tipo da branch. main e develop são permanentes; os demais são temporários e devem ser integrados depois.");

        TextField ticketField = new TextField();
        ticketField.setPromptText("Ex.: 123 (opcional)");
        UiUtils.tooltip(ticketField,
                "Número ou código da tarefa/chamado. Ex.: 123, FPY-45. Pode ficar vazio.");

        TextField descriptionField = new TextField();
        descriptionField.setPromptText("Ex.: controle-bios");
        UiUtils.tooltip(descriptionField,
                "Descrição curta da tarefa. Use hífens entre palavras; acentos e espaços são convertidos automaticamente.");

        CheckBox checkoutBox = new CheckBox("Alternar para a branch após criar");
        checkoutBox.setSelected(true);
        UiUtils.tooltip(checkoutBox,
                "Se marcado, a nova branch se torna a branch ativa do repositório.");

        Label previewCaption = new Label("Nome que será criado:");
        previewCaption.getStyleClass().add("hint-label");
        Label preview = new Label();
        preview.getStyleClass().add("branch-preview");
        preview.setWrapText(true);

        Label convention = new Label("Padrão: tipo/numero-chamado-descricao   •   "
                + "Ex.: feature/123-controle-bios");
        convention.getStyleClass().add("hint-label");
        convention.setWrapText(true);

        preview.textProperty().bind(Bindings.createStringBinding(
                () -> BranchType.buildName(typeBox.getValue(),
                        ticketField.getText(), descriptionField.getText()),
                typeBox.valueProperty(), ticketField.textProperty(), descriptionField.textProperty()));

        BooleanBinding valid = Bindings.createBooleanBinding(() -> {
            BranchType type = typeBox.getValue();
            return type != null
                    && (type.isPermanent() || !BranchType.slugify(descriptionField.getText()).isEmpty());
        }, typeBox.valueProperty(), descriptionField.textProperty());

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(18));
        int row = 0;
        grid.add(new Label("Tipo:"), 0, row);
        grid.add(typeBox, 1, row++);
        grid.add(new Label("Nº do chamado:"), 0, row);
        grid.add(ticketField, 1, row++);
        grid.add(new Label("Descrição:"), 0, row);
        grid.add(descriptionField, 1, row++);
        grid.add(checkoutBox, 1, row++);
        grid.add(previewCaption, 0, row);
        grid.add(preview, 1, row++);
        grid.add(convention, 1, row);

        VBox content = new VBox(grid);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setMinWidth(580);
        UiUtils.applyStyleTo(dialog);

        dialog.setOnShown(e -> {
            Button button = (Button) dialog.getDialogPane().lookupButton(create);
            if (button != null) {
                button.disableProperty().bind(valid.not());
                UiUtils.tooltip(button, "Cria a branch com o nome mostrado no rótulo de prévia.");
            }
            UiUtils.tooltip(dialog.getDialogPane(), ButtonType.CANCEL, "Cancela a criação da branch.");
            descriptionField.requestFocus();
        });

        dialog.setResultConverter(button -> {
            if (button == create && valid.get()) {
                return new Result(preview.getText(), checkoutBox.isSelected());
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
                return;
            }
            String prefix = item.getPrefix().isEmpty() ? "outro" : item.getPrefix();
            setText(prefix + "  —  " + item.getLabel());
            setStyle("-fx-text-fill: " + item.getColor() + ";");
        }
    }
}
