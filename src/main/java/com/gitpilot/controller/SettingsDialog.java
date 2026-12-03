package com.gitpilot.controller;

import com.gitpilot.git.GitService;
import com.gitpilot.model.AppSettings;
import com.gitpilot.model.BranchPattern;
import com.gitpilot.model.BranchType;
import com.gitpilot.service.AppContext;
import com.gitpilot.util.PopupFixer;
import com.gitpilot.util.UiUtils;

import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.util.Locale;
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
        dialog.setHeaderText("Preferências da aplicação, do Git, do editor e do Gitea");

        ButtonType save = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);

        // ---------------- Git e projetos ----------------
        TextField nameField = new TextField(settings.getGitUserName());
        TextField emailField = new TextField(settings.getGitUserEmail());
        TextField projectsField = new TextField(settings.getDefaultProjectsDir());
        TextField gitField = new TextField(settings.getGitExecutable());
        UiUtils.tooltip(nameField, "Nome usado nos commits (git user.name).");
        UiUtils.tooltip(emailField, "E-mail usado nos commits (git user.email).");
        UiUtils.tooltip(projectsField, "Pasta padrão onde projetos são criados ou clonados.");
        UiUtils.tooltip(gitField, "Caminho do executável git. Deixe \"git\" se ele estiver no PATH.");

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
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Executável do Git");
            File current = new File(gitField.getText());
            if (current.getParentFile() != null && current.getParentFile().isDirectory()) {
                chooser.setInitialDirectory(current.getParentFile());
            }
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Executável", "*.exe", "*.cmd", "*.bat"));
            File chosen = chooser.showOpenDialog(owner);
            if (chosen != null) {
                gitField.setText(chosen.getAbsolutePath());
            }
        });
        HBox gitBox = new HBox(6, gitField, browseGit);
        HBox.setHgrow(gitField, Priority.ALWAYS);

        GridPane gitGrid = grid();
        int gitRow = 0;
        gitGrid.add(new Label("Nome do Git (user.name)"), 0, gitRow);
        gitGrid.add(nameField, 1, gitRow++);
        gitGrid.add(new Label("E-mail do Git (user.email)"), 0, gitRow);
        gitGrid.add(emailField, 1, gitRow++);
        gitGrid.add(new Label("Diretório padrão dos projetos"), 0, gitRow);
        gitGrid.add(projectsBox, 1, gitRow++);
        gitGrid.add(new Label("Executável do Git"), 0, gitRow);
        gitGrid.add(gitBox, 1, gitRow);

        // ---------------- Branches ----------------
        TextField developerField = new TextField(settings.getBranchDeveloper());
        UiUtils.tooltip(developerField,
                "Usuário usado no início do nome das branches (ex.: rsimplicio). "
                        + "Se vazio, o nome do Git é usado como sugestão.");

        ComboBox<BranchPattern> branchPatternBox = new ComboBox<>();
        PopupFixer.watchComboBox(branchPatternBox);
        branchPatternBox.getItems().addAll(BranchPattern.values());
        branchPatternBox.getSelectionModel().select(BranchPattern.fromKey(settings.getBranchPattern()));
        branchPatternBox.setMaxWidth(Double.MAX_VALUE);
        UiUtils.setTooltip(branchPatternBox,
                "Formato do nome das novas branches. \"Desenvolvedor / tipo / descrição\" é o padrão "
                        + "da empresa; \"Tipo / descrição\" usa apenas tipo e descrição.");

        Label patternExample = new Label();
        patternExample.getStyleClass().add("hint-label");
        patternExample.setWrapText(true);
        patternExample.textProperty().bind(Bindings.createStringBinding(() -> {
            BranchPattern pattern = branchPatternBox.getValue();
            if (pattern == null) {
                return "";
            }
            return "Formato: " + pattern.getConvention() + "  •  exemplo: " + pattern.getExample();
        }, branchPatternBox.valueProperty()));

        developerField.disableProperty().bind(Bindings.createBooleanBinding(
                () -> branchPatternBox.getValue() == null || !branchPatternBox.getValue().usesDeveloper(),
                branchPatternBox.valueProperty()));

        GridPane branchGrid = grid();
        int branchRow = 0;
        branchGrid.add(new Label("Usuário para branches (Gitea)"), 0, branchRow);
        branchGrid.add(developerField, 1, branchRow++);
        branchGrid.add(new Label("Padrão de nome da branch"), 0, branchRow);
        branchGrid.add(branchPatternBox, 1, branchRow++);
        branchGrid.add(new Label(""), 0, branchRow);
        branchGrid.add(patternExample, 1, branchRow);

        // ---------------- Editor ----------------
        TextField editorField = new TextField(settings.getEditorCommand());
        UiUtils.tooltip(editorField,
                "Comando para abrir o projeto no seu editor. Exemplos: code; notepad++; "
                        + "\"C:\\Program Files\\Microsoft VS Code\\Code.exe\". "
                        + "Use {path} para indicar a pasta, senão ela é adicionada ao final.");
        editorField.setPromptText("code");

        Button browseEditor = new Button("...");
        UiUtils.tooltip(browseEditor, "Localizar o executável do editor.");
        browseEditor.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Executável do editor");
            File current = new File(editorField.getText().replace("\"", "").trim());
            if (current.getParentFile() != null && current.getParentFile().isDirectory()) {
                chooser.setInitialDirectory(current.getParentFile());
            }
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Executável", "*.exe", "*.cmd", "*.bat"));
            File chosen = chooser.showOpenDialog(owner);
            if (chosen != null) {
                String path = chosen.getAbsolutePath();
                editorField.setText(path.contains(" ") ? '"' + path + '"' : path);
            }
        });
        HBox editorBox = new HBox(6, editorField, browseEditor);
        HBox.setHgrow(editorField, Priority.ALWAYS);

        Label editorHint = new Label("Abrir com o botão \"Editor\" ou Ctrl + Shift + E. "
                + "Comandos com espaços no caminho devem usar aspas. Não há execução de shell.");
        editorHint.getStyleClass().add("hint-label");
        editorHint.setWrapText(true);

        GridPane editorGrid = grid();
        editorGrid.add(new Label("Comando do editor"), 0, 0);
        editorGrid.add(editorBox, 1, 0);
        editorGrid.add(new Label(""), 0, 1);
        editorGrid.add(editorHint, 1, 1);

        // ---------------- Gitea ----------------
        TextField giteaUrlField = new TextField(settings.getGiteaUrl());
        giteaUrlField.setPromptText("https://gitea.empresa.com");
        UiUtils.tooltip(giteaUrlField,
                "URL base do servidor Gitea. Ex.: https://gitea.empresa.com. "
                        + "Sem token de acesso ainda; autenticação é feita na próxima fase.");
        TextField giteaUserField = new TextField(settings.getGiteaUser());
        UiUtils.tooltip(giteaUserField, "Usuário usado para autenticar na API do Gitea.");

        Label giteaHint = new Label("O token de acesso será armazenado no Windows Credential Manager, "
                + "nunca em texto puro no SQLite. Disponível na próxima fase.");
        giteaHint.getStyleClass().add("hint-label");
        giteaHint.setWrapText(true);

        GridPane giteaGrid = grid();
        int giteaRow = 0;
        giteaGrid.add(new Label("URL do servidor Gitea"), 0, giteaRow);
        giteaGrid.add(giteaUrlField, 1, giteaRow++);
        giteaGrid.add(new Label("Usuário no Gitea"), 0, giteaRow);
        giteaGrid.add(giteaUserField, 1, giteaRow++);
        giteaGrid.add(new Label(""), 0, giteaRow);
        giteaGrid.add(giteaHint, 1, giteaRow);

        // ---------------- Interface ----------------
        ComboBox<String> themeBox = new ComboBox<>();
        PopupFixer.watchComboBox(themeBox);
        themeBox.getItems().addAll("Escuro", "Claro");
        themeBox.getSelectionModel().select(
                "light".equals(settings.getTheme()) ? "Claro" : "Escuro");
        themeBox.setMaxWidth(Double.MAX_VALUE);
        CheckBox confirmBox = new CheckBox("Solicitar confirmacao antes de operações destrutivas");
        confirmBox.setSelected(settings.isConfirmDestructive());
        UiUtils.tooltip(confirmBox, "Pedir confirmação antes de descartar, excluir, mesclar ou outra ação destrutiva.");
        TextField historyField = new TextField(String.valueOf(settings.getHistoryPageSize()));
        UiUtils.tooltip(historyField, "Quantidade de commits carregados no histórico.");

        GridPane uiGrid = grid();
        int uiRow = 0;
        uiGrid.add(new Label("Tema"), 0, uiRow);
        uiGrid.add(themeBox, 1, uiRow++);
        uiGrid.add(new Label("Registros no histórico"), 0, uiRow);
        uiGrid.add(historyField, 1, uiRow++);
        uiGrid.add(new Label(""), 0, uiRow);
        uiGrid.add(confirmBox, 1, uiRow);

        // ---------------- Conteúdo ----------------
        VBox content = new VBox(10);
        content.setPadding(new Insets(4, 12, 12, 12));
        content.getChildren().addAll(
                section("Git e projetos"), gitGrid,
                section("Branches"), branchGrid,
                section("Editor de código"), editorGrid,
                section("Gitea"), giteaGrid,
                section("Interface"), uiGrid);

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(540);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        dialog.getDialogPane().setContent(scroll);
        dialog.getDialogPane().setMinWidth(720);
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

        // ---------------- Validação ----------------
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
        if (version == null || !version.toLowerCase(Locale.ROOT).contains("git")) {
            UiUtils.error("Executável do Git inválido",
                    "O caminho informado não parece ser o executável do Git.");
            return false;
        }

        String giteaUrl = normalizeGiteaUrl(giteaUrlField.getText());
        if (!giteaUrl.isEmpty()
                && !giteaUrl.toLowerCase(Locale.ROOT).startsWith("http://")
                && !giteaUrl.toLowerCase(Locale.ROOT).startsWith("https://")) {
            UiUtils.error("Gitea inválido",
                    "A URL do Gitea deve começar com http:// ou https://.");
            return false;
        }

        // ---------------- Persistência ----------------
        settings.setGitUserName(nameField.getText().trim());
        settings.setGitUserEmail(emailField.getText().trim());
        settings.setBranchDeveloper(BranchType.slugify(developerField.getText()));
        BranchPattern branchPattern = branchPatternBox.getValue() == null
                ? BranchPattern.fromKey(settings.getBranchPattern()) : branchPatternBox.getValue();
        settings.setBranchPattern(branchPattern.getKey());
        settings.setDefaultProjectsDir(projectsField.getText().trim());
        settings.setGitExecutable(executable);
        settings.setEditorCommand(editorField.getText().trim());
        settings.setGiteaUrl(giteaUrl);
        settings.setGiteaUser(giteaUserField.getText().trim());
        settings.setTheme("Claro".equals(themeBox.getSelectionModel().getSelectedItem())
                ? "light" : "dark");
        settings.setConfirmDestructive(confirmBox.isSelected());
        settings.setHistoryPageSize(parseInt(historyField.getText(), settings.getHistoryPageSize()));
        context.saveSettings(settings);
        return true;
    }

    private static GridPane grid() {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        return grid;
    }

    private static Label section(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("section-label");
        VBox.setMargin(label, new Insets(8, 0, 2, 0));
        return label;
    }

    private static String normalizeGiteaUrl(String value) {
        String url = value == null ? "" : value.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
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
