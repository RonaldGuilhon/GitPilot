package com.gitpilot.controller;

import com.gitpilot.model.BranchInfo;
import com.gitpilot.model.BranchPattern;
import com.gitpilot.model.BranchType;
import com.gitpilot.service.AppContext;
import com.gitpilot.service.GitSafety;
import com.gitpilot.service.WorkspaceService;
import com.gitpilot.util.UiUtils;
import com.gitpilot.view.BranchDialog;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.io.File;
import java.util.Optional;

/**
 * Aba de gerenciamento de branches.
 */
public class BranchesTab {

    private final AppContext context;
    private final WorkspaceService workspace;

    private final BorderPane root = new BorderPane();
    private final TableView<BranchInfo> table = new TableView<>();
    private final Button abortMerge = new Button("Abortar merge");
    private final Button newBranch = new Button("Nova branch guiada");
    private final Label patternCaption = new Label();

    public BranchesTab(AppContext context, WorkspaceService workspace) {
        this.context = context;
        this.workspace = workspace;

        table.setItems(workspace.branches());
        table.setPlaceholder(new Label("Nenhuma branch encontrada."));

        TableColumn<BranchInfo, String> nameCol = new TableColumn<>("Branch");
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getName()));
        nameCol.setPrefWidth(260);

        TableColumn<BranchInfo, String> categoryCol = new TableColumn<>("Categoria");
        categoryCol.setCellValueFactory(d -> new SimpleStringProperty(
                BranchType.fromName(d.getValue().getName()).getLabel()));
        categoryCol.setCellFactory(column -> new CategoryCell());
        categoryCol.setPrefWidth(230);

        TableColumn<BranchInfo, String> typeCol = new TableColumn<>("Tipo");
        typeCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTypeLabel()));
        typeCol.setPrefWidth(80);

        TableColumn<BranchInfo, String> currentCol = new TableColumn<>("Atual");
        currentCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().isCurrent() ? "*" : ""));
        currentCol.setPrefWidth(60);

        TableColumn<BranchInfo, String> upstreamCol = new TableColumn<>("Upstream");
        upstreamCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUpstream()));
        upstreamCol.setPrefWidth(200);

        TableColumn<BranchInfo, String> patternCol = new TableColumn<>("Padrão");
        patternCol.setCellValueFactory(d -> new SimpleStringProperty(
                BranchType.isCompliant(d.getValue().getName()) ? "OK" : "Fora do padrão"));
        patternCol.setCellFactory(column -> new PatternCell());
        patternCol.setPrefWidth(120);

        TableColumn<BranchInfo, String> syncCol = new TableColumn<>("Sincronização");
        syncCol.setCellValueFactory(d -> new SimpleStringProperty(syncText(d.getValue())));
        syncCol.setPrefWidth(140);

        table.getColumns().add(nameCol);
        table.getColumns().add(categoryCol);
        table.getColumns().add(typeCol);
        table.getColumns().add(patternCol);
        table.getColumns().add(currentCol);
        table.getColumns().add(upstreamCol);
        table.getColumns().add(syncCol);

        UiUtils.tooltip(newBranch, "Monta e valida o nome conforme o padrão configurado "
                + "(desenvolvedor/tipo/descricao ou tipo/descricao). Atalho Ctrl + N.");
        newBranch.setOnAction(e -> createBranch());
        Button checkout = new Button("Alternar");
        UiUtils.tooltip(checkout,
                "Muda para a branch selecionada. Se ela for remota, cria uma branch local correspondente.");
        checkout.setOnAction(e -> checkoutBranch());
        Button merge = new Button("Merge na atual");
        UiUtils.tooltip(merge,
                "Incorpora a branch selecionada na branch ativa do repositório.");
        merge.setOnAction(e -> mergeBranch());
        Button rename = new Button("Renomear");
        UiUtils.tooltip(rename, "Altera o nome de uma branch local selecionada.");
        rename.setOnAction(e -> renameBranch());
        Button delete = new Button("Excluir");
        delete.getStyleClass().add("danger-button");
        UiUtils.tooltip(delete,
                "Exclui a branch local selecionada. A branch atual e as branches remotas não podem ser excluídas.");
        delete.setOnAction(e -> deleteBranch());
        Button refresh = new Button("Atualizar");
        UiUtils.tooltip(refresh, "Recarrega branches, status e sincronização do repositório.");
        refresh.setOnAction(e -> workspace.refreshAll());

        abortMerge.getStyleClass().add("danger-button");
        UiUtils.tooltip(abortMerge, "Cancelar o merge em andamento e voltar ao estado anterior");
        abortMerge.setOnAction(e -> abortMerge());

        HBox toolbar = new HBox(8, newBranch, checkout, merge, rename, delete,
                abortMerge, refresh);
        toolbar.setPadding(new Insets(10, 12, 10, 12));
        toolbar.setAlignment(Pos.CENTER_LEFT);

        root.setTop(toolbar);
        root.setCenter(table);
        root.setBottom(buildLegend());
        root.getStyleClass().add("branches-pane");

        workspace.statusProperty().addListener((obs, old, value) -> updateConflictState());
        updateConflictState();
        refreshPattern();
    }

    /** Atualiza textos e validações quando o padrão de branch é alterado nas configurações. */
    public void refreshPattern() {
        BranchPattern pattern = pattern();
        patternCaption.setText("Padrão configurado: " + pattern.getConvention()
                + "  •  categorias reconhecidas (main e develop são permanentes):");
        table.refresh();
    }

    private BranchPattern pattern() {
        return BranchPattern.fromKey(context.getSettings().getBranchPattern());
    }

    private void updateConflictState() {
        com.gitpilot.model.RepositoryStatus status = workspace.getStatus();
        boolean conflicts = status != null && status.hasConflicts();
        abortMerge.setVisible(conflicts);
        abortMerge.setManaged(conflicts);
    }

    private void abortMerge() {
        File dir = dir();
        if (dir == null) {
            return;
        }
        if (!UiUtils.confirm("Abortar merge",
                "Cancelar o merge em andamento?\nAs alterações não confirmadas do merge serão descartadas.")) {
            return;
        }
        workspace.runOperation("Abortar merge",
                () -> context.getGitService().mergeAbort(dir));
    }

    /** Legenda colorida dos tipos reconhecidos pelo GitPilot. */
    private Node buildLegend() {
        patternCaption.getStyleClass().add("hint-label");
        patternCaption.setWrapText(true);

        FlowPane chips = new FlowPane(8, 6);
        chips.setPadding(new Insets(4, 12, 8, 12));
        for (BranchType type : BranchType.values()) {
            if (!type.isIdentified()) {
                continue;
            }
            Label chip = new Label(type.getPrefix() + "  ·  " + type.getLabel());
            chip.getStyleClass().add("branch-type-chip");
            chip.setStyle("-fx-text-fill: " + type.getColor() + ";");
            UiUtils.setTooltip(chip, type.getDescription()
                    + (type.isPermanent() ? " (permanente)" : " (temporária)"));
            chips.getChildren().add(chip);
        }
        return new VBox(patternCaption, chips);
    }

    public Node getContent() {
        return root;
    }

    private String syncText(BranchInfo b) {
        if (b.getAhead() < 0 && b.getBehind() < 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (b.getAhead() > 0) {
            sb.append("enviar ").append(b.getAhead());
        }
        if (b.getBehind() > 0) {
            if (sb.length() > 0) {
                sb.append(" / ");
            }
            sb.append("receber ").append(b.getBehind());
        }
        return sb.length() == 0 ? "sincronizada" : sb.toString();
    }

    private void createBranch() {
        File dir = dir();
        if (dir == null) {
            return;
        }
        String developer = context.getSettings().getBranchDeveloper();
        if (developer == null || developer.isEmpty()) {
            developer = context.getSettings().getGitUserName();
        }
        BranchPattern pattern = pattern();
        javafx.stage.Window owner = root.getScene() == null ? null : root.getScene().getWindow();
        Optional<BranchDialog.Result> result = BranchDialog.show(owner, developer, pattern);
        if (!result.isPresent()) {
            return;
        }
        String branchName = result.get().getName();
        boolean checkout = result.get().isCheckout();
        if (!result.get().getDeveloper().isEmpty()) {
            context.rememberDeveloper(result.get().getDeveloper());
        }
        workspace.runOperation("Criação de branch",
                () -> context.getGitService().createBranch(dir, branchName, checkout, null));
    }

    private void checkoutBranch() {
        File dir = dir();
        BranchInfo selected = table.getSelectionModel().getSelectedItem();
        if (dir == null || selected == null) {
            UiUtils.warn("Alternar branch", "Selecione uma branch.");
            return;
        }
        if (selected.isCurrent()) {
            UiUtils.info("Alternar branch", "A branch selecionada já esta ativa.");
            return;
        }
        if (!GitSafety.confirmCheckout(workspace, selected.getName())) {
            return;
        }
        if (selected.isRemote()) {
            String remoteName = selected.getName();
            String localName = remoteName.substring(remoteName.indexOf('/') + 1);
            boolean createLocal = UiUtils.confirm("Alternar branch",
                    "Criar branch local '" + localName + "' a partir de '" + remoteName + "'?");
            if (!createLocal) {
                return;
            }
            workspace.runOperation("Checkout",
                    () -> context.getGitService().createBranch(dir, localName, true, remoteName));
        } else {
            workspace.runOperation("Checkout", () -> context.getGitService().checkout(dir, selected.getName()));
        }
    }

    private void mergeBranch() {
        File dir = dir();
        BranchInfo selected = table.getSelectionModel().getSelectedItem();
        if (dir == null || selected == null) {
            UiUtils.warn("Merge", "Selecione a branch de origem do merge.");
            return;
        }
        if (selected.isCurrent()) {
            UiUtils.warn("Merge", "A branch de origem não pode ser a branch atual.");
            return;
        }
        String source = selected.getName();
        if (!GitSafety.confirmMerge(workspace, source)) {
            return;
        }
        if (!UiUtils.confirm("Merge",
                "Fazer merge de '" + source + "' na branch atual?")) {
            return;
        }
        workspace.runOperation("Merge", () -> {
            context.getGitService().merge(dir, source);
        });
    }

    private void renameBranch() {
        File dir = dir();
        BranchInfo selected = table.getSelectionModel().getSelectedItem();
        if (dir == null || selected == null) {
            UiUtils.warn("Renomear branch", "Selecione uma branch local.");
            return;
        }
        if (selected.isRemote()) {
            UiUtils.warn("Renomear branch", "Somente branches locais podem ser renomeadas.");
            return;
        }
        Optional<String> name = UiUtils.prompt("Renomear branch", "Novo nome:", selected.getName());
        if (!name.isPresent() || name.get().trim().isEmpty()) {
            return;
        }
        String newName = name.get().trim();
        if (!BranchType.isCompliant(newName, pattern())
                && !UiUtils.confirm("Renomear branch",
                "O nome '" + newName + "' não segue o padrão "
                        + pattern().getConvention() + ".\n"
                        + "Deseja renomear mesmo assim?")) {
            return;
        }
        workspace.runOperation("Renomeação de branch",
                () -> context.getGitService().renameBranch(dir, selected.getName(), newName));
    }

    private void deleteBranch() {
        File dir = dir();
        BranchInfo selected = table.getSelectionModel().getSelectedItem();
        if (dir == null || selected == null) {
            UiUtils.warn("Excluir branch", "Selecione uma branch local.");
            return;
        }
        if (selected.isRemote()) {
            UiUtils.warn("Excluir branch", "Branches remotas não podem ser excluidas localmente.");
            return;
        }
        if (selected.isCurrent()) {
            UiUtils.warn("Excluir branch", "Não é possível excluir a branch atual.");
            return;
        }
        if (!UiUtils.confirm("Excluir branch",
                "Excluir a branch local '" + selected.getName() + "'?")) {
            return;
        }
        workspace.runOperation("Exclusão de branch",
                () -> context.getGitService().deleteBranch(dir, selected.getName(), false));
    }

    /** Célula que informa se a branch segue a convenção configurada. */
    private final class PatternCell extends TableCell<BranchInfo, String> {
        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            if (empty || value == null || getTableRow() == null || getTableRow().getItem() == null) {
                setText(null);
                setStyle("");
                setTooltip(null);
                return;
            }
            BranchInfo branch = (BranchInfo) getTableRow().getItem();
            BranchPattern pattern = pattern();
            boolean ok = BranchType.isCompliant(branch.getName(), pattern);
            setText(ok ? "OK" : "Fora do padrão");
            setStyle("-fx-text-fill: " + (ok ? "#4caf50" : "#f2545b") + ";");
            UiUtils.setTooltip(this, ok
                    ? "Nome conforme a convenção: " + pattern.getConvention()
                            + " (ou branch permanente)."
                    : "Nome fora da convenção. Use " + pattern.getConvention()
                            + ", por exemplo " + pattern.getExample() + ".");
        }
    }

    /** Célula que identifica visualmente a categoria da branch. */
    private static final class CategoryCell extends TableCell<BranchInfo, String> {
        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            if (empty || value == null || getTableRow() == null || getTableRow().getItem() == null) {
                setText(null);
                setStyle("");
                setTooltip(null);
                return;
            }
            BranchInfo branch = (BranchInfo) getTableRow().getItem();
            BranchType type = BranchType.fromName(branch.getName());
            setText((type.isIdentified() ? type.getPrefix() + "  ·  " : "") + value);
            setStyle("-fx-text-fill: " + type.getColor() + ";");
            UiUtils.setTooltip(this, type.getDescription()
                    + (type.isPermanent() ? " (permanente)" : " (temporária)"));
        }
    }

    private File dir() {
        return workspace.getCurrentRepository() == null ? null
                : workspace.getCurrentRepository().getDirectory();
    }
}
