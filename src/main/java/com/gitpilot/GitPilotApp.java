package com.gitpilot;

import com.gitpilot.controller.MainController;
import com.gitpilot.service.AppContext;
import com.gitpilot.util.Async;
import com.gitpilot.util.PopupFixer;
import com.gitpilot.util.UiUtils;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Ponto de entrada da aplicacao GitPilot.
 */
public class GitPilotApp extends Application {

    private AppContext context;

    @Override
    public void start(Stage stage) {
        try {
            context = AppContext.create();
        } catch (RuntimeException e) {
            UiUtils.error("GitPilot", "Falha ao inicializar a aplicacao:\n" + e.getMessage());
            return;
        }

        String css = resolveStylesheet(context.getSettings().getTheme());
        UiUtils.setStylesheet(css);

        MainController controller = new MainController(context, stage);
        Scene scene = new Scene(controller.getRoot(), 1360, 840);
        scene.getStylesheets().add(css);
        PopupFixer.watchScene(scene);

        stage.setTitle("GitPilot");
        stage.setScene(scene);
        stage.setMinWidth(1120);
        stage.setMinHeight(720);
        stage.show();

        controller.initialize();
    }

    private String resolveStylesheet(String theme) {
        String resource = "light".equals(theme) ? "/css/light-theme.css" : "/css/dark-theme.css";
        java.net.URL url = GitPilotApp.class.getResource(resource);
        if (url == null) {
            url = GitPilotApp.class.getResource("/css/dark-theme.css");
        }
        return url == null ? "" : url.toExternalForm();
    }

    @Override
    public void stop() {
        Async.shutdown();
        if (context != null) {
            context.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
