package com.gitpilot.view;

import com.gitpilot.util.Async;
import com.gitpilot.util.UiUtils;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.File;

/**
 * Janela de progresso da clonagem: barra de progresso, fase atual e a saida do Git
 * mostrada em tempo real, com opcao de cancelar.
 */
public final class CloneProgressDialog {

    private final Stage stage = new Stage();
    private final ProgressBar bar = new ProgressBar();
    private final Label status = new Label("Iniciando clone...");
    private final TextArea log = new TextArea();

    private Runnable onCancel;
    private boolean finished;

    public CloneProgressDialog(Window owner, String url, File target) {
        if (owner != null) {
            stage.initOwner(owner);
        }
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Clonando repositório");
        stage.setResizable(true);

        Label urlLabel = new Label(url);
        urlLabel.getStyleClass().add("mono-label");
        urlLabel.setWrapText(true);

        Label targetLabel = new Label("Destino: " + target.getAbsolutePath());
        targetLabel.getStyleClass().add("hint-label");
        targetLabel.setWrapText(true);

        bar.setPrefWidth(520);
        bar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);

        status.setWrapText(true);

        log.setEditable(false);
        log.setWrapText(true);
        log.setPrefRowCount(10);
        log.getStyleClass().add("message-area");
        VBox.setVgrow(log, Priority.ALWAYS);

        Button cancel = new Button("Cancelar");
        UiUtils.tooltip(cancel, "Interromper a clonagem em andamento.");
        cancel.setOnAction(e -> {
            cancel.setDisable(true);
            status.setText("Cancelando...");
            bar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
            if (onCancel != null) {
                onCancel.run();
            }
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox buttons = new HBox(spacer, cancel);
        buttons.setAlignment(Pos.CENTER_RIGHT);

        VBox box = new VBox(10, urlLabel, targetLabel, bar, status, log, buttons);
        box.setPadding(new Insets(16));
        box.setPrefSize(620, 460);

        stage.setScene(new Scene(box));
        UiUtils.applyStyleTo(stage);
        stage.setOnCloseRequest(e -> {
            if (!finished && onCancel != null) {
                onCancel.run();
            }
        });
    }

    /** Define a acao executada ao cancelar (normalmente encerra o processo do Git). */
    public void setOnCancel(Runnable onCancel) {
        this.onCancel = onCancel;
    }

    public void show() {
        stage.show();
    }

    /** Fecha a janela e ignora linhas que chegarem depois. */
    public void close() {
        finished = true;
        stage.close();
    }

    /** Adiciona uma linha da saida do Git; pode ser chamado de qualquer thread. */
    public void appendLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return;
        }
        final String text = line.trim();
        Async.ui(() -> {
            if (finished) {
                return;
            }
            log.appendText(text + System.lineSeparator());
            log.positionCaret(log.getLength());
            log.setScrollTop(Double.MAX_VALUE);
            status.setText(text);
            if (isProgressPhase(text)) {
                double percent = parsePercent(text);
                if (percent >= 0) {
                    bar.setProgress(percent / 100.0);
                }
            }
        });
    }

    /** Fases locais cujo percentual serve para a barra; as remotas ("remote:") nao contam. */
    private static boolean isProgressPhase(String line) {
        return line.startsWith("Receiving objects")
                || line.startsWith("Resolving deltas")
                || line.startsWith("Updating files")
                || line.startsWith("Compressing objects");
    }

    /** Extrai o primeiro percentual inteiro da linha, ou -1 se nao houver. */
    private static double parsePercent(String line) {
        int percentIndex = line.indexOf('%');
        if (percentIndex <= 0) {
            return -1;
        }
        int start = percentIndex;
        while (start > 0 && Character.isDigit(line.charAt(start - 1))) {
            start--;
        }
        if (start == percentIndex) {
            return -1;
        }
        try {
            return Double.parseDouble(line.substring(start, percentIndex));
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
