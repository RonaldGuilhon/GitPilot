package com.gitpilot.view;

import com.gitpilot.util.UiUtils;

import javafx.geometry.Insets;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

/**
 * Dialogo com os atalhos de teclado disponiveis na aplicacao.
 */
public final class ShortcutsDialog {

    private ShortcutsDialog() {
    }

    public static void show(Window owner) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Atalhos de teclado");
        dialog.setHeaderText("Atalhos disponíveis em todo o GitPilot");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        GridPane grid = new GridPane();
        grid.setHgap(24);
        grid.setVgap(8);
        grid.setPadding(new Insets(18));

        int row = 0;
        row = add(grid, row, "Abrir este painel de ajuda", "F1");
        row = add(grid, row, "Buscar repositório na lateral", "Ctrl + F");
        row = add(grid, row, "Adicionar repositório existente", "Ctrl + Shift + A");
        row = add(grid, row, "Clonar repositório remoto", "Ctrl + Shift + C");
        row = add(grid, row, "Nova branch guiada", "Ctrl + N");
        row = add(grid, row, "Abrir repositório no editor configurado", "Ctrl + Shift + E");
        row = add(grid, row, "Atualizar dados do repositório", "F5");
        row = add(grid, row, "Buscar alterações no remoto (Fetch)", "Ctrl + Shift + F");
        row = add(grid, row, "Receber alterações (Pull)", "Ctrl + Shift + P");
        row = add(grid, row, "Enviar alterações (Push)", "Ctrl + P");
        row = add(grid, row, "Criar commit com a mensagem digitada", "Ctrl + Enter");
        row = add(grid, row, "Alternar tema claro/escuro", "Ctrl + T");
        row = add(grid, row, "Abrir configurações", "Ctrl + ,");
        row = add(grid, row, "Ir para Repositório / Dashboard / Branches / Tags / Remotes / Atividade",
                "Ctrl + 1 até Ctrl + 6");

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().setMinWidth(620);
        UiUtils.applyStyleTo(dialog);
        dialog.setOnShown(e -> UiUtils.tooltip(dialog.getDialogPane(), ButtonType.CLOSE,
                "Fechar a ajuda."));
        dialog.showAndWait();
    }

    private static int add(GridPane grid, int row, String action, String shortcut) {
        Label actionLabel = new Label(action);
        actionLabel.setWrapText(true);
        Label keyLabel = new Label(shortcut);
        keyLabel.getStyleClass().add("shortcut-key");
        grid.add(actionLabel, 0, row);
        grid.add(keyLabel, 1, row);
        return row + 1;
    }
}
