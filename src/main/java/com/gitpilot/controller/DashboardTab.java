package com.gitpilot.controller;

import com.gitpilot.model.CommitInfo;
import com.gitpilot.model.RepositoryInfo;
import com.gitpilot.model.RepositoryStatus;
import com.gitpilot.service.AppContext;
import com.gitpilot.util.Async;
import com.gitpilot.util.UiUtils;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.io.File;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Painel inicial com indicadores gerais dos repositórios cadastrados.
 */
public class DashboardTab {

    private final AppContext context;
    private final BorderPane root = new BorderPane();
    private final Label totalValue = new Label("0");
    private final Label pendingValue = new Label("0");
    private final Label syncedValue = new Label("0");
    private final Label unpushedValue = new Label("0");
    private final ListView<String> recentProjects = new ListView<>();
    private final ListView<String> recentCommits = new ListView<>();
    private final ProgressIndicator progress = new ProgressIndicator();

    public DashboardTab(AppContext context) {
        this.context = context;

        Label title = new Label("Dashboard");
        title.getStyleClass().add("panel-title");

        Button refresh = new Button("Atualizar indicadores");
        UiUtils.tooltip(refresh,
                "Lê novamente o status de todos os repositórios e recalcula os cartões e listas.");
        refresh.setOnAction(e -> refresh());

        HBox header = new HBox(12, title, refresh);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(12, 16, 12, 16));

        GridPane cards = new GridPane();
        cards.setHgap(14);
        cards.setVgap(14);
        cards.setPadding(new Insets(4, 16, 8, 16));
        cards.add(card("Projetos cadastrados", totalValue), 0, 0);
        cards.add(card("Com alterações pendentes", pendingValue), 1, 0);
        cards.add(card("Sincronizados", syncedValue), 2, 0);
        cards.add(card("Commits não enviados", unpushedValue), 3, 0);

        recentProjects.getStyleClass().add("dashboard-list");
        recentCommits.getStyleClass().add("dashboard-list");

        VBox left = new VBox(6, sectionLabel("Ultimos projetos acessados"), recentProjects);
        VBox right = new VBox(6, sectionLabel("Ultimos commits realizados"), recentCommits);
        VBox.setVgrow(recentProjects, Priority.ALWAYS);
        VBox.setVgrow(recentCommits, Priority.ALWAYS);
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);

        HBox lists = new HBox(14, left, right);
        lists.setPadding(new Insets(4, 16, 16, 16));
        VBox.setVgrow(lists, Priority.ALWAYS);

        progress.setMaxSize(28, 28);
        progress.setVisible(false);

        HBox topBar = new HBox(header, progress);
        HBox.setHgrow(header, Priority.ALWAYS);
        topBar.setAlignment(Pos.CENTER_LEFT);

        VBox content = new VBox(topBar, cards, lists);
        VBox.setVgrow(lists, Priority.ALWAYS);

        root.setCenter(content);
        root.getStyleClass().add("dashboard-pane");
    }

    public Node getContent() {
        return root;
    }

    private Label sectionLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("section-label");
        return l;
    }

    private VBox card(String title, Label value) {
        value.getStyleClass().add("card-value");
        Label caption = new Label(title);
        caption.getStyleClass().add("card-caption");
        caption.setWrapText(true);
        VBox box = new VBox(4, value, caption);
        box.getStyleClass().add("stat-card");
        box.setPrefWidth(210);
        box.setPrefHeight(86);
        return box;
    }

    public void refresh() {
        progress.setVisible(true);
        recentProjects.setPlaceholder(new Label("Carregando..."));
        Async.call(this::collect, this::apply, error -> {
            progress.setVisible(false);
            recentProjects.setPlaceholder(new Label("Falha ao carregar indicadores."));
            UiUtils.error("Dashboard", error.getMessage());
        });
    }

    private DashboardData collect() {
        DashboardData data = new DashboardData();
        List<RepositoryInfo> repositories = context.getRepositoryService().findAll();
        data.total = repositories.size();
        for (RepositoryInfo repo : repositories) {
            File dir = repo.getDirectory();
            if (dir == null || !dir.isDirectory()) {
                continue;
            }
            try {
                RepositoryStatus status = context.getGitService().status(dir);
                if (!status.getEntries().isEmpty()) {
                    data.pending++;
                }
                if (status.getAhead() > 0) {
                    data.unpushed++;
                }
                if (status.getAhead() == 0 && status.getBehind() == 0
                        && !status.getUpstream().isEmpty()) {
                    data.synced++;
                }
                List<CommitInfo> commits = context.getGitService().log(dir, 5);
                for (CommitInfo c : commits) {
                    data.commits.add(new RepoCommit(repo.getName(), c));
                }
            } catch (RuntimeException ex) {
                // repositório inválido: ignora apenas este item
            }
        }
        Collections.sort(data.commits, (a, b) -> parseDate(b.commit.getDate()).compareTo(parseDate(a.commit.getDate())));
        if (data.commits.size() > 15) {
            data.commits = new ArrayList<>(data.commits.subList(0, 15));
        }
        return data;
    }

    private OffsetDateTime parseDate(String iso) {
        try {
            return OffsetDateTime.parse(iso);
        } catch (Exception e) {
            return OffsetDateTime.MIN;
        }
    }

    private void apply(DashboardData data) {
        progress.setVisible(false);
        totalValue.setText(String.valueOf(data.total));
        pendingValue.setText(String.valueOf(data.pending));
        syncedValue.setText(String.valueOf(data.synced));
        unpushedValue.setText(String.valueOf(data.unpushed));

        recentProjects.getItems().clear();
        for (RepositoryInfo repo : context.getRepositoryService().findRecent(10)) {
            recentProjects.getItems().add(repo.getName() + "   " + repo.getPath());
        }
        if (recentProjects.getItems().isEmpty()) {
            recentProjects.setPlaceholder(new Label("Nenhum projeto acessado ainda."));
        }

        recentCommits.getItems().clear();
        for (RepoCommit rc : data.commits) {
            recentCommits.getItems().add("[" + rc.repository + "] " + rc.commit.getShortHash()
                    + "  " + rc.commit.getSubject() + "  (" + UiUtils.formatDate(rc.commit.getDate()) + ")");
        }
        if (recentCommits.getItems().isEmpty()) {
            recentCommits.setPlaceholder(new Label("Nenhum commit registrado."));
        }
    }

    private static final class DashboardData {
        int total;
        int pending;
        int synced;
        int unpushed;
        List<RepoCommit> commits = new ArrayList<>();
    }

    private static final class RepoCommit {
        final String repository;
        final CommitInfo commit;

        RepoCommit(String repository, CommitInfo commit) {
            this.repository = repository;
            this.commit = commit;
        }
    }
}
