package com.gitpilot.controller;

import com.gitpilot.model.BranchInfo;
import com.gitpilot.model.RepositoryInfo;
import com.gitpilot.model.RepositoryStatus;
import com.gitpilot.service.AppContext;
import com.gitpilot.service.RepositoryService;
import com.gitpilot.service.WorkspaceService;
import com.gitpilot.util.Async;
import com.gitpilot.util.UiUtils;
import com.gitpilot.view.FormDialog;
import com.gitpilot.view.RepositoryCell;

import javafx.beans.value.ChangeListener;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;

import java.awt.Desktop;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Controlador da janela principal: menu lateral, painel superior e abas.
 */
public class MainController {

    private final AppContext context;
    private final Stage stage;
    private final WorkspaceService workspace;
    private final RepositoryService repositoryService;

    private final BorderPane root = new BorderPane();
    private final TabPane tabPane = new TabPane();

    private final ListView<RepositoryInfo> favoritesList = new ListView<>();
    private final ListView<RepositoryInfo> recentList = new ListView<>();
    private final ListView<RepositoryInfo> allList = new ListView<>();

    private final Label nameLabel = new Label("Nenhum repositorio selecionado");
    private final Label pathLabel = new Label("");
    private final Label syncLabel = new Label("");
    private final ComboBox<BranchInfo> branchCombo = new ComboBox<>();
    private final ProgressIndicator busyIndicator = new ProgressIndicator();
    private final ProgressIndicator busyIndicatorTop = new ProgressIndicator();

    private final ChangesTab changesTab;
    private final HistoryTab historyTab;
    private final BranchesTab branchesTab;
    private final TagsTab tagsTab;
    private final RemotesTab remotesTab;
    private final DashboardTab dashboardTab;

    private boolean suppressSelection;
    private boolean suppressBranchEvent;

    public MainController(AppContext context, Stage stage) {
        this.context = context;
        this.stage = stage;
        this.workspace = context.getWorkspaceService();
        this.repositoryService = context.getRepositoryService();

        this.changesTab = new ChangesTab(context, workspace);
        this.historyTab = new HistoryTab(context, workspace);
        this.branchesTab = new BranchesTab(context, workspace);
        this.tagsTab = new TagsTab(context, workspace);
        this.remotesTab = new RemotesTab(context, workspace);
        this.dashboardTab = new DashboardTab(context);

        root.setLeft(buildSidebar());
        root.setTop(buildHeader());
        root.setCenter(buildTabs());
        root.getStyleClass().add("main-root");
    }

    public Parent getRoot() {
        return root;
    }

    public void initialize() {
        reloadRepositories();
        dashboardTab.refresh();
        stage.titleProperty().bind(workspace.branchLabelProperty()
                .concat(" - GitPilot"));
    }

    // ------------------------------------------------------------------
    // Menu lateral
    // ------------------------------------------------------------------

    private Node buildSidebar() {
        Label brand = new Label("GitPilot");
        brand.getStyleClass().add("brand");
        Label version = new Label(safeGitVersion());
        version.getStyleClass().add("brand-sub");

        Button dashboard = new Button("Dashboard");
        dashboard.getStyleClass().add("sidebar-action");
        dashboard.setMaxWidth(Double.MAX_VALUE);
        dashboard.setOnAction(e -> {
            tabPane.getSelectionModel().select(0);
            dashboardTab.refresh();
        });

        configureList(favoritesList, 110);
        configureList(recentList, 110);
        configureList(allList, 220);
        VBox.setVgrow(allList, Priority.ALWAYS);

        ContextMenu menu = buildRepositoryContextMenu();
        favoritesList.setContextMenu(menu);
        recentList.setContextMenu(menu);
        allList.setContextMenu(menu);

        Button addButton = new Button("Adicionar repositorio");
        addButton.getStyleClass().add("primary-button");
        addButton.setMaxWidth(Double.MAX_VALUE);
        addButton.setOnAction(e -> addRepository());

        Button cloneButton = new Button("Clonar repositorio");
        cloneButton.setMaxWidth(Double.MAX_VALUE);
        cloneButton.setOnAction(e -> cloneRepository());

        Button settingsButton = new Button("Configuracoes");
        settingsButton.getStyleClass().add("sidebar-action");
        settingsButton.setMaxWidth(Double.MAX_VALUE);
        settingsButton.setOnAction(e -> openSettings());

        busyIndicator.setMaxSize(20, 20);
        busyIndicator.visibleProperty().bind(workspace.busyProperty());
        HBox busyBox = new HBox(8, busyIndicator, new Label("Processando..."));
        busyBox.setAlignment(Pos.CENTER_LEFT);
        busyBox.setPadding(new Insets(4, 0, 4, 0));
        busyBox.visibleProperty().bind(workspace.busyProperty());
        busyBox.managedProperty().bind(workspace.busyProperty());

        VBox sidebar = new VBox(brand, version, dashboard,
                sectionLabel("Favoritos"), favoritesList,
                sectionLabel("Recentes"), recentList,
                sectionLabel("Todos os repositorios"), allList,
                addButton, cloneButton, busyBox, settingsButton);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setSpacing(6);
        sidebar.setPadding(new Insets(14, 12, 14, 12));
        sidebar.setPrefWidth(290);
        sidebar.setMinWidth(250);
        return sidebar;
    }

    private Label sectionLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("sidebar-section");
        VBox.setMargin(label, new Insets(10, 0, 0, 0));
        return label;
    }

    private void configureList(ListView<RepositoryInfo> list, double height) {
        list.setPrefHeight(height);
        list.setMinHeight(70);
        list.setPlaceholder(new Label("Vazio"));
        list.getSelectionModel().selectedItemProperty().addListener(
                (ChangeListener<RepositoryInfo>) (obs, old, selected) -> {
                    if (!suppressSelection && selected != null) {
                        openRepository(selected);
                    }
                });
        list.setCellFactory(lv -> new RepositoryCell());
    }

    private ContextMenu buildRepositoryContextMenu() {
        ContextMenu menu = new ContextMenu();

        MenuItem open = new MenuItem("Abrir");
        open.setOnAction(e -> openRepository(selectedRepository()));
        MenuItem openFolder = new MenuItem("Abrir pasta no Explorer");
        openFolder.setOnAction(e -> openFolder(selectedRepository()));
        MenuItem favorite = new MenuItem("Alternar favorito");
        favorite.setOnAction(e -> toggleFavorite());
        MenuItem rename = new MenuItem("Renomear (apenas na lista)");
        rename.setOnAction(e -> renameRepository());
        MenuItem remove = new MenuItem("Remover do GitPilot");
        remove.setOnAction(e -> removeRepository());

        menu.getItems().addAll(open, openFolder, favorite, rename,
                new SeparatorMenuItem(), remove);
        return menu;
    }

    private RepositoryInfo selectedRepository() {
        if (allList.getSelectionModel().getSelectedItem() != null) {
            return allList.getSelectionModel().getSelectedItem();
        }
        if (favoritesList.getSelectionModel().getSelectedItem() != null) {
            return favoritesList.getSelectionModel().getSelectedItem();
        }
        return recentList.getSelectionModel().getSelectedItem();
    }

    private void reloadRepositories() {
        suppressSelection = true;
        RepositoryInfo current = workspace.getCurrentRepository();
        favoritesList.getItems().setAll(repositoryService.findFavorites());
        recentList.getItems().setAll(repositoryService.findRecent(8));
        allList.getItems().setAll(repositoryService.findAll());
        selectInLists(current);
        suppressSelection = false;
    }

    private void selectInLists(RepositoryInfo repo) {
        selectInList(favoritesList, repo);
        selectInList(recentList, repo);
        selectInList(allList, repo);
    }

    private void selectInList(ListView<RepositoryInfo> list, RepositoryInfo repo) {
        if (repo == null) {
            list.getSelectionModel().clearSelection();
            return;
        }
        int index = list.getItems().indexOf(repo);
        if (index >= 0) {
            list.getSelectionModel().select(index);
        } else {
            list.getSelectionModel().clearSelection();
        }
    }

    private void openRepository(RepositoryInfo repo) {
        if (repo == null) {
            return;
        }
        File dir = repo.getDirectory();
        if (dir == null || !dir.isDirectory()) {
            UiUtils.error("Repositorio indisponivel",
                    "A pasta nao existe mais:\n" + repo.getPath());
            return;
        }
        repositoryService.touch(repo);
        workspace.open(repo);
        reloadRepositories();
        tabPane.getSelectionModel().select(1);
    }

    private void addRepository() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Selecione a pasta do repositorio Git");
        File initial = new File(context.getSettings().getDefaultProjectsDir());
        if (initial.isDirectory()) {
            chooser.setInitialDirectory(initial);
        }
        File chosen = chooser.showDialog(stage);
        if (chosen == null) {
            return;
        }
        try {
            RepositoryInfo repo = repositoryService.add(chosen);
            reloadRepositories();
            openRepository(repo);
        } catch (IllegalArgumentException e) {
            UiUtils.error("Adicionar repositorio", e.getMessage());
        }
    }

    private void cloneRepository() {
        Map<String, String> initial = new LinkedHashMap<>();
        initial.put("URL do repositorio", "");
        initial.put("Pasta de destino", context.getSettings().getDefaultProjectsDir());
        Optional<Map<String, String>> result = FormDialog.show("Clonar repositorio",
                "Clonar um repositorio remoto para o disco local", initial);
        if (!result.isPresent()) {
            return;
        }
        String url = result.get().get("URL do repositorio");
        String targetPath = result.get().get("Pasta de destino");
        if (url.isEmpty() || targetPath.isEmpty()) {
            UiUtils.warn("Clonar repositorio", "Informe a URL e a pasta de destino.");
            return;
        }
        File target = new File(targetPath);
        if (target.exists() && target.isDirectory() && target.list() != null && target.list().length > 0) {
            UiUtils.warn("Clonar repositorio",
                    "A pasta de destino ja existe e nao esta vazia:\n" + target.getAbsolutePath());
            return;
        }
        if (target.getParentFile() != null && !target.getParentFile().isDirectory()) {
            UiUtils.warn("Clonar repositorio",
                    "A pasta destino pai nao existe:\n" + target.getParentFile().getAbsolutePath());
            return;
        }

        workspace.busyProperty().set(true);
        Async.run(() -> {
            String error = null;
            try {
                context.getGitService().cloneRepository(url, target);
            } catch (Throwable t) {
                error = t.getMessage();
            }
            context.getActivityService().log(null, "Clone", error == null, error == null ? url : error);
            final String failure = error;
            Async.ui(() -> {
                workspace.busyProperty().set(false);
                if (failure != null) {
                    UiUtils.error("Clonar repositorio", failure);
                    return;
                }
                try {
                    RepositoryInfo repo = repositoryService.add(target);
                    reloadRepositories();
                    openRepository(repo);
                    UiUtils.info("Clone concluido", "Repositorio clonado em:\n" + target.getAbsolutePath());
                } catch (RuntimeException e) {
                    UiUtils.error("Clone concluido com aviso",
                            "O clone foi concluido, mas o repositorio nao pode ser cadastrado: "
                                    + e.getMessage());
                }
            });
        });
    }

    private void toggleFavorite() {
        RepositoryInfo repo = selectedRepository();
        if (repo == null) {
            return;
        }
        repositoryService.setFavorite(repo, !repo.isFavorite());
        reloadRepositories();
    }

    private void renameRepository() {
        RepositoryInfo repo = selectedRepository();
        if (repo == null) {
            return;
        }
        Optional<String> name = UiUtils.prompt("Renomear repositorio",
                "Nome exibido na lista:", repo.getName());
        if (!name.isPresent() || name.get().trim().isEmpty()) {
            return;
        }
        repositoryService.rename(repo, name.get().trim());
        reloadRepositories();
    }

    private void removeRepository() {
        RepositoryInfo repo = selectedRepository();
        if (repo == null) {
            return;
        }
        if (!UiUtils.confirm("Remover repositorio",
                "Remover '" + repo.getName() + "' da lista do GitPilot?\n"
                        + "Os arquivos no disco NAO serao alterados.")) {
            return;
        }
        repositoryService.remove(repo);
        if (repo.equals(workspace.getCurrentRepository())) {
            workspace.close();
        }
        reloadRepositories();
        dashboardTab.refresh();
    }

    private void openFolder(RepositoryInfo repo) {
        if (repo == null || repo.getDirectory() == null) {
            return;
        }
        openFolderInSystem(repo.getDirectory());
    }

    private void openFolderInSystem(File folder) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(folder);
            } else {
                Runtime.getRuntime().exec(new String[]{"explorer", folder.getAbsolutePath()});
            }
        } catch (Exception e) {
            UiUtils.error("Abrir pasta", "Nao foi possivel abrir a pasta: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Painel superior
    // ------------------------------------------------------------------

    private Node buildHeader() {
        nameLabel.getStyleClass().add("repo-title");
        pathLabel.getStyleClass().add("repo-path");
        syncLabel.getStyleClass().add("sync-label");

        branchCombo.setPrefWidth(240);
        branchCombo.setDisable(true);
        branchCombo.setCellFactory(lv -> new BranchCell());
        branchCombo.setButtonCell(new BranchCell());
        branchCombo.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, selected) -> {
                    if (!suppressBranchEvent && selected != null) {
                        checkoutBranch(selected);
                    }
                });

        Button fetch = new Button("Fetch");
        fetch.setOnAction(e -> doFetch());
        Button pull = new Button("Pull");
        pull.setOnAction(e -> doPull());
        Button push = new Button("Push");
        push.getStyleClass().add("primary-button");
        push.setOnAction(e -> doPush());
        Button openFolder = new Button("Abrir pasta");
        openFolder.setOnAction(e -> openFolder(workspace.getCurrentRepository()));
        Button refresh = new Button("Atualizar");
        refresh.setOnAction(e -> workspace.refreshAll());

        busyIndicatorTop.setMaxSize(18, 18);
        busyIndicatorTop.visibleProperty().bind(workspace.busyProperty());

        HBox actions = new HBox(8, fetch, pull, push, openFolder, refresh, busyIndicatorTop);
        actions.setAlignment(Pos.CENTER_LEFT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox titleRow = new HBox(10, nameLabel, spacer);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        HBox branchRow = new HBox(10, new Label("Branch:"), branchCombo, syncLabel);
        branchRow.setAlignment(Pos.CENTER_LEFT);

        VBox header = new VBox(6, titleRow, pathLabel, branchRow, actions);
        header.getStyleClass().add("repo-header");
        header.setPadding(new Insets(14, 16, 12, 16));

        workspace.branches().addListener((ListChangeListener<BranchInfo>) c -> syncBranchCombo());
        workspace.branchLabelProperty().addListener((obs, o, n) -> updateHeaderState());
        workspace.statusProperty().addListener((obs, o, n) -> updateHeaderState());

        nameLabel.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(
                () -> workspace.getCurrentRepository() == null
                        ? "Nenhum repositorio selecionado"
                        : workspace.getCurrentRepository().getName(),
                workspace.currentRepositoryProperty()));
        pathLabel.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(
                () -> workspace.getCurrentRepository() == null
                        ? "" : workspace.getCurrentRepository().getPath(),
                workspace.currentRepositoryProperty()));
        syncLabel.textProperty().bind(workspace.syncLabelProperty());

        return header;
    }

    private void updateHeaderState() {
        boolean hasRepo = workspace.getCurrentRepository() != null;
        branchCombo.setDisable(!hasRepo);
        if (!hasRepo) {
            suppressBranchEvent = true;
            branchCombo.getSelectionModel().clearSelection();
            suppressBranchEvent = false;
        }
    }

    private void syncBranchCombo() {
        suppressBranchEvent = true;
        BranchInfo currentBranch = null;
        for (BranchInfo b : workspace.branches()) {
            if (b.isCurrent()) {
                currentBranch = b;
                break;
            }
        }
        branchCombo.getItems().setAll(workspace.branches());
        if (currentBranch != null) {
            branchCombo.getSelectionModel().select(currentBranch);
        } else {
            branchCombo.getSelectionModel().clearSelection();
        }
        suppressBranchEvent = false;
    }

    private void checkoutBranch(BranchInfo branch) {
        RepositoryInfo repo = workspace.getCurrentRepository();
        if (repo == null || branch == null || branch.isCurrent()) {
            return;
        }
        final File dir = repo.getDirectory();
        if (branch.isRemote()) {
            String remoteName = branch.getName();
            String localName = remoteName.substring(remoteName.indexOf('/') + 1);
            boolean localExists = false;
            for (BranchInfo b : workspace.branches()) {
                if (!b.isRemote() && b.getName().equals(localName)) {
                    localExists = true;
                    break;
                }
            }
            final boolean exists = localExists;
            workspace.runOperation("Checkout", () -> {
                if (exists) {
                    context.getGitService().checkout(dir, localName);
                } else {
                    context.getGitService().createBranch(dir, localName, true, remoteName);
                }
            });
        } else {
            workspace.runOperation("Checkout",
                    () -> context.getGitService().checkout(dir, branch.getName()));
        }
    }

    private void doFetch() {
        File dir = currentDir();
        if (dir == null) {
            return;
        }
        String remote = context.getGitService().defaultRemote(dir);
        workspace.runOperation("Fetch",
                () -> context.getGitService().fetch(dir, remote),
                () -> UiUtils.info("Fetch", "Busca concluida com sucesso."));
    }

    private void doPull() {
        File dir = currentDir();
        if (dir == null) {
            return;
        }
        if (!UiUtils.confirm("Pull",
                "Baixar e integrar as alteracoes do repositorio remoto na branch atual?")) {
            return;
        }
        workspace.runOperation("Pull",
                () -> context.getGitService().pull(dir),
                () -> UiUtils.info("Pull", "Atualizacao concluida com sucesso."));
    }

    private void doPush() {
        File dir = currentDir();
        if (dir == null) {
            return;
        }
        RepositoryStatus status = workspace.getStatus();
        if (status == null) {
            return;
        }
        if (context.getGitService().remotes(dir).isEmpty()) {
            UiUtils.warn("Push", "Nenhum remote configurado. Adicione um remote na aba Remotes.");
            return;
        }
        if (status.isDetached() || status.getBranch() == null || status.getBranch().isEmpty()) {
            UiUtils.warn("Push", "Nao ha branch ativa para enviar.");
            return;
        }
        String remote = context.getGitService().defaultRemote(dir);
        String branch = status.getBranch();
        boolean setUpstream = status.getUpstream() == null || status.getUpstream().isEmpty();
        String message = "Enviar a branch '" + branch + "' para '" + remote + "'?";
        if (setUpstream) {
            message += "\nO upstream sera configurado automaticamente.";
        }
        if (status.getAhead() == 0 && !setUpstream) {
            message += "\nNao ha commits locais pendentes de envio.";
        }
        if (!UiUtils.confirm("Push", message)) {
            return;
        }
        workspace.runOperation("Push",
                () -> context.getGitService().push(dir, remote, branch, setUpstream),
                () -> UiUtils.info("Push", "Envio concluido com sucesso."));
    }

    private File currentDir() {
        RepositoryInfo repo = workspace.getCurrentRepository();
        if (repo == null) {
            UiUtils.warn("GitPilot", "Nenhum repositorio aberto.");
            return null;
        }
        return repo.getDirectory();
    }

    // ------------------------------------------------------------------
    // Abas
    // ------------------------------------------------------------------

    private Node buildTabs() {
        Tab dashboard = new Tab("Dashboard", dashboardTab.getContent());
        Tab changes = new Tab("Alteracoes", changesTab.getContent());
        Tab history = new Tab("Historico", historyTab.getContent());
        Tab branches = new Tab("Branches", branchesTab.getContent());
        Tab tags = new Tab("Tags", tagsTab.getContent());
        Tab remotes = new Tab("Remotes", remotesTab.getContent());
        dashboard.setClosable(false);
        changes.setClosable(false);
        history.setClosable(false);
        branches.setClosable(false);
        tags.setClosable(false);
        remotes.setClosable(false);
        tabPane.getTabs().addAll(dashboard, changes, history, branches, tags, remotes);
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabPane.getSelectionModel().selectedItemProperty().addListener((obs, old, tab) -> {
            if (tab == dashboard) {
                dashboardTab.refresh();
            }
        });
        return tabPane;
    }

    private void openSettings() {
        String previousTheme = context.getSettings().getTheme();
        boolean saved = SettingsDialog.show(stage, context);
        if (!saved) {
            return;
        }
        changesTab.refreshAuthor();
        String newTheme = context.getSettings().getTheme();
        if (!previousTheme.equals(newTheme)) {
            applyTheme(newTheme);
        }
        workspace.refreshAll();
    }

    private void applyTheme(String theme) {
        String resource = "light".equals(theme) ? "/css/light-theme.css" : "/css/dark-theme.css";
        try {
            String css = MainController.class.getResource(resource).toExternalForm();
            stage.getScene().getStylesheets().setAll(css);
            UiUtils.setStylesheet(css);
        } catch (RuntimeException e) {
            // tema indisponivel: mantem o atual
        }
    }

    private String safeGitVersion() {
        try {
            return context.getGitService().gitVersion();
        } catch (RuntimeException e) {
            return "Git nao encontrado";
        }
    }

    /** Celula do combo de branches. */
    private static final class BranchCell extends ListCell<BranchInfo> {
        @Override
        protected void updateItem(BranchInfo item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                return;
            }
            String label = item.getName();
            if (item.isCurrent()) {
                label = label + "  (atual)";
            } else if (item.isRemote()) {
                label = label + "  (remota)";
            }
            setText(label);
        }
    }
}
