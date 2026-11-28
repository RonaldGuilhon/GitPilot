package com.gitpilot.controller;

import com.gitpilot.model.BranchInfo;
import com.gitpilot.model.BranchType;
import com.gitpilot.model.RepositoryInfo;
import com.gitpilot.model.RepositoryStatus;
import com.gitpilot.service.AppContext;
import com.gitpilot.service.RepositoryService;
import com.gitpilot.service.WorkspaceService;
import com.gitpilot.util.Async;
import com.gitpilot.util.UiUtils;
import com.gitpilot.view.FormDialog;
import com.gitpilot.view.RepositoryCell;
import com.gitpilot.view.ShortcutsDialog;

import javafx.beans.binding.Bindings;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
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
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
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
    private final TextField searchField = new TextField();
    private final ObservableList<RepositoryInfo> allRepositories = FXCollections.observableArrayList();
    private final FilteredList<RepositoryInfo> filteredRepositories = new FilteredList<>(allRepositories);
    private final StackPane welcomePane = new StackPane();

    private final Label nameLabel = new Label("Nenhum repositório selecionado");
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
    private final ActivityTab activityTab;

    private final Button themeButton = new Button();
    private Tab dashboardTabPane;
    private Tab changesTabPane;
    private Tab historyTabPane;
    private Tab branchesTabPane;
    private Tab tagsTabPane;
    private Tab remotesTabPane;
    private Tab activityTabPane;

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
        this.activityTab = new ActivityTab(context);

        root.setLeft(buildSidebar());
        root.setTop(buildHeader());
        root.setCenter(buildCenter());
        root.getStyleClass().add("main-root");
    }

    public Parent getRoot() {
        return root;
    }

    public void initialize() {
        reloadRepositories();
        restoreLastRepository();
        dashboardTab.refresh();
        activityTab.refresh();
        updateThemeButton();
        if (stage.getScene() != null) {
            installShortcuts(stage.getScene());
        }
        stage.titleProperty().bind(Bindings.createStringBinding(() -> {
            RepositoryInfo repo = workspace.getCurrentRepository();
            if (repo == null) {
                return "GitPilot";
            }
            String branch = workspace.getBranchLabel();
            return branch == null || branch.isEmpty() || "-".equals(branch)
                    ? repo.getName() + " - GitPilot"
                    : repo.getName() + " — " + branch + " - GitPilot";
        }, workspace.currentRepositoryProperty(), workspace.branchLabelProperty()));
    }

    private void restoreLastRepository() {
        String path = context.getSettings().getLastRepositoryPath();
        if (path == null || path.trim().isEmpty()) {
            return;
        }
        for (RepositoryInfo repo : repositoryService.findAll()) {
            if (path.equals(repo.getPath()) && repo.getDirectory() != null
                    && repo.getDirectory().isDirectory()) {
                openRepository(repo);
                return;
            }
        }
        context.rememberRepository("");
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
        UiUtils.tooltip(dashboard, "Visão geral dos repositórios (Ctrl + 1)");
        dashboard.setOnAction(e -> {
            tabPane.getSelectionModel().select(dashboardTabPane);
            dashboardTab.refresh();
        });

        searchField.setPromptText("Buscar repositório (Ctrl + F)");
        searchField.getStyleClass().add("repo-search");
        searchField.textProperty().addListener((obs, old, value) -> applyRepositoryFilter());
        Button clearSearch = new Button("×");
        clearSearch.getStyleClass().add("clear-search");
        UiUtils.tooltip(clearSearch, "Limpar busca");
        clearSearch.setOnAction(e -> searchField.clear());
        clearSearch.visibleProperty().bind(Bindings.isNotEmpty(searchField.textProperty()));
        clearSearch.managedProperty().bind(Bindings.isNotEmpty(searchField.textProperty()));
        HBox searchBox = new HBox(4, searchField, clearSearch);
        HBox.setHgrow(searchField, Priority.ALWAYS);
        searchBox.setAlignment(Pos.CENTER_LEFT);

        configureList(favoritesList, 100);
        configureList(recentList, 100);
        configureList(allList, 200);
        allList.setItems(filteredRepositories);
        VBox.setVgrow(allList, Priority.ALWAYS);

        ContextMenu menu = buildRepositoryContextMenu();
        favoritesList.setContextMenu(menu);
        recentList.setContextMenu(menu);
        allList.setContextMenu(menu);

        Button addButton = new Button("Adicionar repositório");
        addButton.getStyleClass().add("primary-button");
        addButton.setMaxWidth(Double.MAX_VALUE);
        UiUtils.tooltip(addButton, "Adicionar repositório existente (Ctrl + Shift + A)");
        addButton.setOnAction(e -> addRepository());

        Button cloneButton = new Button("Clonar repositório");
        cloneButton.setMaxWidth(Double.MAX_VALUE);
        UiUtils.tooltip(cloneButton, "Clonar repositório remoto (Ctrl + Shift + C)");
        cloneButton.setOnAction(e -> cloneRepository());

        UiUtils.tooltip(themeButton, "Alternar tema claro/escuro (Ctrl + T)");
        themeButton.getStyleClass().add("sidebar-action");
        themeButton.setMaxWidth(Double.MAX_VALUE);
        themeButton.setOnAction(e -> toggleTheme());

        Button helpButton = new Button("Atalhos de teclado");
        helpButton.getStyleClass().add("sidebar-action");
        helpButton.setMaxWidth(Double.MAX_VALUE);
        UiUtils.tooltip(helpButton, "Ver atalhos de teclado (F1)");
        helpButton.setOnAction(e -> ShortcutsDialog.show(stage));

        Button settingsButton = new Button("Configurações");
        settingsButton.getStyleClass().add("sidebar-action");
        settingsButton.setMaxWidth(Double.MAX_VALUE);
        UiUtils.tooltip(settingsButton, "Abrir configurações (Ctrl + ,)");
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
                sectionLabel("Todos os repositórios"), searchBox, allList,
                addButton, cloneButton, busyBox, themeButton, helpButton, settingsButton);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setSpacing(6);
        sidebar.setPadding(new Insets(14, 12, 14, 12));
        sidebar.setPrefWidth(290);
        sidebar.setMinWidth(250);
        return sidebar;
    }

    private void applyRepositoryFilter() {
        String query = normalize(searchField.getText());
        filteredRepositories.setPredicate(repo -> {
            if (query.isEmpty()) {
                return true;
            }
            return normalize(repo.getName()).contains(query)
                    || normalize(repo.getPath()).contains(query);
        });
        allList.setPlaceholder(new Label(query.isEmpty()
                ? "Nenhum repositório cadastrado."
                : "Nenhum repositório encontrado para '" + searchField.getText() + "'."));
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String plain = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD);
        return plain.replaceAll("\\p{InCombiningDiacriticalMarks}+", "").toLowerCase();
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
        allRepositories.setAll(repositoryService.findAll());
        applyRepositoryFilter();
        selectInLists(current);
        suppressSelection = false;
        updateEmptyState(allRepositories.isEmpty());
    }

    private void updateEmptyState(boolean empty) {
        welcomePane.setVisible(empty);
        welcomePane.setManaged(empty);
        tabPane.setVisible(!empty);
        tabPane.setManaged(!empty);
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
            UiUtils.error("Repositório indisponível",
                    "A pasta não existe mais:\n" + repo.getPath());
            return;
        }
        repositoryService.touch(repo);
        context.rememberRepository(repo.getPath());
        workspace.open(repo);
        reloadRepositories();
        tabPane.getSelectionModel().select(changesTabPane);
    }

    private void addRepository() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Selecione a pasta do repositório Git");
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
            UiUtils.error("Adicionar repositório", e.getMessage());
        }
    }

    private void cloneRepository() {
        Map<String, String> initial = new LinkedHashMap<>();
        initial.put("URL do repositório", "");
        initial.put("Pasta de destino", context.getSettings().getDefaultProjectsDir());
        Optional<Map<String, String>> result = FormDialog.show("Clonar repositório",
                "Clonar um repositório remoto para o disco local", initial);
        if (!result.isPresent()) {
            return;
        }
        String url = result.get().get("URL do repositório");
        String targetPath = result.get().get("Pasta de destino");
        if (url.isEmpty() || targetPath.isEmpty()) {
            UiUtils.warn("Clonar repositório", "Informe a URL e a pasta de destino.");
            return;
        }
        File target = new File(targetPath);
        if (target.exists() && target.isDirectory() && target.list() != null && target.list().length > 0) {
            UiUtils.warn("Clonar repositório",
                    "A pasta de destino já existe e não esta vazia:\n" + target.getAbsolutePath());
            return;
        }
        if (target.getParentFile() != null && !target.getParentFile().isDirectory()) {
            UiUtils.warn("Clonar repositório",
                    "A pasta destino pai não existe:\n" + target.getParentFile().getAbsolutePath());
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
                    UiUtils.error("Clonar repositório", failure);
                    return;
                }
                try {
                    RepositoryInfo repo = repositoryService.add(target);
                    reloadRepositories();
                    openRepository(repo);
                    UiUtils.info("Clone concluído", "Repositório clonado em:\n" + target.getAbsolutePath());
                } catch (RuntimeException e) {
                    UiUtils.error("Clone concluído com aviso",
                            "O clone foi concluído, mas o repositório não pode ser cadastrado: "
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
        Optional<String> name = UiUtils.prompt("Renomear repositório",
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
        if (!UiUtils.confirm("Remover repositório",
                "Remover '" + repo.getName() + "' da lista do GitPilot?\n"
                        + "Os arquivos no disco NÃO serao alterados.")) {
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
            UiUtils.error("Abrir pasta", "Não foi possível abrir a pasta: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Painel superior
    // ------------------------------------------------------------------

    private Node buildHeader() {
        nameLabel.getStyleClass().add("repo-title");
        pathLabel.getStyleClass().add("repo-path");
        syncLabel.getStyleClass().add("sync-label");

        branchCombo.setPrefWidth(310);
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
        UiUtils.tooltip(fetch, "Buscar alterações no remoto (Ctrl + Shift + F)");
        fetch.setOnAction(e -> doFetch());
        Button pull = new Button("Pull");
        UiUtils.tooltip(pull, "Receber alterações do remoto (Ctrl + Shift + P)");
        pull.setOnAction(e -> doPull());
        Button push = new Button("Push");
        push.getStyleClass().add("primary-button");
        UiUtils.tooltip(push, "Enviar alterações para o remoto (Ctrl + P)");
        push.setOnAction(e -> doPush());
        Button openFolder = new Button("Abrir pasta");
        UiUtils.tooltip(openFolder, "Abrir a pasta do repositório no Explorer");
        openFolder.setOnAction(e -> openFolder(workspace.getCurrentRepository()));
        Button refresh = new Button("Atualizar");
        UiUtils.tooltip(refresh, "Atualizar status, branches e histórico (F5)");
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
                        ? "Nenhum repositório selecionado"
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
                () -> UiUtils.info("Fetch", "Busca concluída com sucesso."));
    }

    private void doPull() {
        File dir = currentDir();
        if (dir == null) {
            return;
        }
        if (!UiUtils.confirm("Pull",
                "Baixar e integrar as alterações do repositório remoto na branch atual?")) {
            return;
        }
        workspace.runOperation("Pull",
                () -> context.getGitService().pull(dir),
                () -> UiUtils.info("Pull", "Atualização concluída com sucesso."));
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
            UiUtils.warn("Push", "Não há branch ativa para enviar.");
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
            message += "\nNão há commits locais pendentes de envio.";
        }
        if (!UiUtils.confirm("Push", message)) {
            return;
        }
        workspace.runOperation("Push",
                () -> context.getGitService().push(dir, remote, branch, setUpstream),
                () -> UiUtils.info("Push", "Envio concluído com sucesso."));
    }

    private File currentDir() {
        RepositoryInfo repo = workspace.getCurrentRepository();
        if (repo == null) {
            UiUtils.warn("GitPilot", "Nenhum repositório aberto.");
            return null;
        }
        return repo.getDirectory();
    }

    // ------------------------------------------------------------------
    // Abas
    // ------------------------------------------------------------------

    private Node buildCenter() {
        buildTabs();
        StackPane center = new StackPane(tabPane, buildWelcomePane());
        StackPane.setAlignment(welcomePane, Pos.CENTER);
        updateEmptyState(true);
        return center;
    }

    private void buildTabs() {
        dashboardTabPane = new Tab("Dashboard", dashboardTab.getContent());
        changesTabPane = new Tab("Alterações", changesTab.getContent());
        historyTabPane = new Tab("Histórico", historyTab.getContent());
        branchesTabPane = new Tab("Branches", branchesTab.getContent());
        tagsTabPane = new Tab("Tags", tagsTab.getContent());
        remotesTabPane = new Tab("Remotes", remotesTab.getContent());
        activityTabPane = new Tab("Atividade", activityTab.getContent());
        Tab[] tabs = new Tab[]{dashboardTabPane, changesTabPane, historyTabPane,
                branchesTabPane, tagsTabPane, remotesTabPane, activityTabPane};
        for (Tab tab : tabs) {
            tab.setClosable(false);
        }
        tabPane.getTabs().setAll(dashboardTabPane, changesTabPane, historyTabPane,
                branchesTabPane, tagsTabPane, remotesTabPane, activityTabPane);
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabPane.getSelectionModel().select(changesTabPane);
        tabPane.getSelectionModel().selectedItemProperty().addListener((obs, old, tab) -> {
            if (tab == dashboardTabPane) {
                dashboardTab.refresh();
            } else if (tab == activityTabPane) {
                activityTab.refresh();
            } else if (tab == changesTabPane) {
                changesTab.focusMessage();
            }
        });
    }

    private Node buildWelcomePane() {
        Label icon = new Label("★");
        icon.getStyleClass().add("welcome-icon");

        Label title = new Label("Bem-vindo ao GitPilot");
        title.getStyleClass().add("welcome-title");

        Label text = new Label("Cadastre um repositório Git local ou clone um repositório remoto "
                + "para começar. Seus dados ficam apenas neste computador.");
        text.getStyleClass().add("welcome-text");
        text.setWrapText(true);
        text.setMaxWidth(520);

        Button add = new Button("Adicionar repositório existente");
        add.getStyleClass().add("primary-button");
        UiUtils.tooltip(add,
                "Seleciona uma pasta que já contém um repositório Git e a cadastra no GitPilot.");
        add.setOnAction(e -> addRepository());
        Button clone = new Button("Clonar repositório remoto");
        UiUtils.tooltip(clone,
                "Baixa um repositório remoto para uma pasta local e o abre no GitPilot.");
        clone.setOnAction(e -> cloneRepository());

        Label tip = new Label("Dica: use F1 para ver os atalhos e Ctrl + Shift + C para clonar.");
        tip.getStyleClass().add("hint-label");

        VBox box = new VBox(14, icon, title, text, new HBox(10, add, clone), tip);
        box.setAlignment(Pos.CENTER);
        box.setSpacing(12);
        box.getStyleClass().add("welcome-pane");
        box.setMaxWidth(620);
        welcomePane.getChildren().add(box);
        return welcomePane;
    }

    private void toggleTheme() {
        String current = context.getSettings().getTheme();
        String next = "light".equals(current) ? "dark" : "light";
        context.getSettings().setTheme(next);
        context.saveSettings(context.getSettings());
        applyTheme(next);
        updateThemeButton();
    }

    private void updateThemeButton() {
        boolean dark = !"light".equals(context.getSettings().getTheme());
        themeButton.setText(dark ? "☀  Tema claro" : "☾  Tema escuro");
        UiUtils.tooltip(themeButton, dark
                ? "Alternar para o tema claro (Ctrl + T)"
                : "Alternar para o tema escuro (Ctrl + T)");
    }

    /** Registra atalhos globais para tornar as ações mais rápidas e previsíveis. */
    public void installShortcuts(Scene scene) {
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F1),
                () -> ShortcutsDialog.show(stage));
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F5),
                () -> workspace.refreshAll());
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.CONTROL_DOWN),
                () -> {
                    if (tabPane.getSelectionModel().getSelectedItem() == activityTabPane) {
                        activityTab.focusFilter();
                    } else if (tabPane.getSelectionModel().getSelectedItem() == historyTabPane) {
                        historyTab.focusFilter();
                    } else {
                        searchField.requestFocus();
                        searchField.selectAll();
                    }
                });
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.A,
                KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN), this::addRepository);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.C,
                KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN), this::cloneRepository);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F,
                KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN), this::doFetch);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.P,
                KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN), this::doPull);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.P, KeyCombination.CONTROL_DOWN),
                this::doPush);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.T, KeyCombination.CONTROL_DOWN),
                this::toggleTheme);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.COMMA, KeyCombination.CONTROL_DOWN),
                this::openSettings);

        KeyCode[] tabKeys = new KeyCode[]{KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3,
                KeyCode.DIGIT4, KeyCode.DIGIT5, KeyCode.DIGIT6, KeyCode.DIGIT7};
        Tab[] tabs = new Tab[]{dashboardTabPane, changesTabPane, historyTabPane,
                branchesTabPane, tagsTabPane, remotesTabPane, activityTabPane};
        for (int i = 0; i < tabs.length; i++) {
            final Tab target = tabs[i];
            scene.getAccelerators().put(new KeyCodeCombination(tabKeys[i], KeyCombination.CONTROL_DOWN),
                    () -> tabPane.getSelectionModel().select(target));
        }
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
        updateThemeButton();
        workspace.refreshAll();
    }

    private void applyTheme(String theme) {
        String resource = "light".equals(theme) ? "/css/light-theme.css" : "/css/dark-theme.css";
        try {
            String css = MainController.class.getResource(resource).toExternalForm();
            stage.getScene().getStylesheets().setAll(css);
            UiUtils.setStylesheet(css);
        } catch (RuntimeException e) {
            // tema indisponível: mantem o atual
        }
    }

    private String safeGitVersion() {
        try {
            return context.getGitService().gitVersion();
        } catch (RuntimeException e) {
            return "Git não encontrado";
        }
    }

    /** Celula do combo de branches. */
    private static final class BranchCell extends ListCell<BranchInfo> {
        @Override
        protected void updateItem(BranchInfo item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setStyle("");
                setTooltip(null);
                return;
            }
            BranchType type = BranchType.fromName(item.getName());
            String label = item.getName();
            if (type.isIdentified()) {
                label = label + "  [" + type.getLabel() + "]";
            }
            if (item.isCurrent()) {
                label = label + "  (atual)";
            } else if (item.isRemote()) {
                label = label + "  (remota)";
            }
            setText(label);
            setStyle(type.isIdentified() ? "-fx-text-fill: " + type.getColor() + ";" : "");
            setTooltip(new javafx.scene.control.Tooltip(type.getDescription()));
        }
    }
}
