package com.gitpilot.controller;

import com.gitpilot.git.GitService;
import com.gitpilot.model.AppSettings;
import com.gitpilot.service.AppContext;
import com.gitpilot.util.PopupFixer;
import com.gitpilot.util.UiUtils;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.stage.DirectoryChooser;
import javafx.stage.Window;

import java.io.File;
import java.util.Optional;

/**
 * Tela de configurações da aplicacao.
 */
public final class SettingsDialog {

    private SettingsDialog() {
    }

    public static boolean show(Window owner, AppContext context) {
        AppSettings settings = context.getSettings();

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Configurações do GitPilot");
        dialog.setHeaderText("Preferências da aplicacao e do Git");

        ButtonType save = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);

        TextField nameField = new TextField(settings.getGitUserName());
        TextField emailField = new TextField(settings.getGitUserEmail());
        TextField developerField = new TextField(settings.getBranchDeveloper());
        UiUtils.tooltip(developerField,
                "Usuário usado no início do nome das branches (ex.: rsimplicio). "
                        + "Se vazio, o nome do Git é usado como sugestão.");
        TextField projectsField = new TextField(settings.getDefaultProjectsDir());
        TextField gitField = new TextField(settings.getGitExecutable());
        ComboBox<String> themeBox = new ComboBox<>();
        PopupFixer.watchComboBox(themeBox);
        themeBox.getItems().addAll("Escuro", "Claro");
        themeBox.getSelectionModel().select(
                "light".equals(settings.getTheme()) ? "Claro" : "Escuro");
        themeBox.setMaxWidth(Double.MAX_VALUE);
        CheckBox confirmBox = new CheckBox("Solicitar confirmacao antes de operações destrutivas");
        confirmBox.setSelected(settings.isConfirmDestructive());
        TextField historyField = new TextField(String.valueOf(settings.getHistoryPageSize()));

        Button browseProjects = new Button("...");
        UiUtils.tooltip(browseProjects, "Escolher a pasta padrão onde projetos são criados/clonados.");
        browseProjects.setOnAction(e -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Diretório padrão dos projetos");
            File current = new File(projectsField.getText());
            if (current.isDirectory()) {
                chooser.setInitialDirectory(current);
            }
            File chosen = chooser.showDialog(owner);
            if (chosen != null) {
                projectsField.setText(chosen.getAbsolutePath());
            }
        });
        HBox projectsBox = new HBox(6, projectsField, browseProjects);
        HBox.setHgrow(projectsField, Priority.ALWAYS);

        Button browseGit = new Button("...");
        UiUtils.tooltip(browseGit, "Localizar o executável git.exe caso ele não esteja no PATH.");
        browseGit.setOnAction(e -> {
            javafx.stage.FileChooser chooser = new javafx.stage.FileChooser();
            chooser.setTitle("Executável do Git");
            File current = new File(gitField.getText());
            if (current.getParentFile() != null && current.getParentFile().isDirectory()) {
                chooser.setInitialDirectory(current.getParentFile());
            }
            File chosen = chooser.showOpenDialog(owner);
            if (chosen != null) {
                gitField.setText(chosen.getAbsolutePath());
            }
        });
        HBox gitBox = new HBox(6, gitField, browseGit);
        HBox.setHgrow(gitField, Priority.ALWAYS);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(18));
        int row = 0;
        grid.add(new Label("Nome do Git (user.name)"), 0, row);
        grid.add(nameField, 1, row++);
        grid.add(new Label("E-mail do Git (user.email)"), 0, row);
        grid.add(emailField, 1, row++);
        grid.add(new Label("Usuário para branches (Gitea)"), 0, row);
        grid.add(developerField, 1, row++);
        grid.add(new Label("Diretório padrão dos projetos"), 0, row);
        grid.add(projectsBox, 1, row++);
        grid.add(new Label("Executável do Git"), 0, row);
        grid.add(gitBox, 1, row++);
        grid.add(new Label("Tema"), 0, row);
        grid.add(themeBox, 1, row++);
        grid.add(new Label("Registros no histórico"), 0, row);
        grid.add(historyField, 1, row++);
        grid.add(new Label(""), 0, row);
        grid.add(confirmBox, 1, row);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().setMinWidth(620);
        UiUtils.applyStyleTo(dialog);
        dialog.setOnShown(e -> {
            UiUtils.setTooltip(themeBox, "Escolha o tema da interface: Escuro ou Claro. "
                    + "A alteração é aplicada ao salvar.");
            UiUtils.tooltip(dialog.getDialogPane(), save, "Salva as preferências e aplica as alterações.");
            UiUtils.tooltip(dialog.getDialogPane(), ButtonType.CANCEL, "Fecha sem salvar alterações.");
        });

        Optional<ButtonType> result = dialog.showAndWait();
        if (!result.isPresent() || result.get() != save) {
            return false;
        }

        String executable = gitField.getText().trim();
        GitService probe = new GitService();
        probe.setGitExecutable(executable);
        String version;
        try {
            version = probe.gitVersion();
        } catch (RuntimeException ex) {
            UiUtils.error("Executável do Git inválido",
                    "Não foi possível executar '" + executable + "':\n" + ex.getMessage());
            return false;
        }
        if (version == null || !version.toLowerCase().contains("git")) {
            UiUtils.error("Executável do Git inválido",
                    "O caminho informado não parece ser o executável do Git.");
            return false;
        }

        settings.setGitUserName(nameField.getText().trim());
        settings.setGitUserEmail(emailField.getText().trim());
        settings.setBranchDeveloper(com.gitpilot.model.BranchType.slugify(developerField.getText()));
        settings.setDefaultProjectsDir(projectsField.getText().trim());
        settings.setGitExecutable(executable);
        settings.setTheme("Claro".equals(themeBox.getSelectionModel().getSelectedItem())
                ? "light" : "dark");
        settings.setConfirmDestructive(confirmBox.isSelected());
        settings.setHistoryPageSize(parseInt(historyField.getText(), settings.getHistoryPageSize()));
        context.saveSettings(settings);
        return true;
    }

    private static int parseInt(String value, int fallback) {
        try {
            int parsed = Integer.parseInt(value.trim());
            return parsed > 0 ? parsed : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
