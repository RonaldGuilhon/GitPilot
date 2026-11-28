package com.gitpilot.util;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Tooltip;
import javafx.stage.Window;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Utilitários de interface: dialogos, confirmacoes e formatacao.
 */
public final class UiUtils {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static String stylesheet;

    private UiUtils() {
    }

    public static void setStylesheet(String css) {
        stylesheet = css;
    }

    public static void info(String title, String message) {
        show(Alert.AlertType.INFORMATION, title, message);
    }

    public static void warn(String title, String message) {
        show(Alert.AlertType.WARNING, title, message);
    }

    public static void error(String title, String message) {
        show(Alert.AlertType.ERROR, title, message == null || message.trim().isEmpty()
                ? "Operação falhou sem detalhes retornados pelo Git." : message);
    }

    private static void show(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.setResizable(true);
        alert.getDialogPane().setMinWidth(520);
        applyStyle(alert.getDialogPane().getScene());
        alert.showAndWait();
    }

    public static boolean confirm(String title, String message) {
        ButtonType confirm = new ButtonType("Confirmar", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, confirm, cancel);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setResizable(true);
        alert.getDialogPane().setMinWidth(520);
        applyStyle(alert.getDialogPane().getScene());
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == confirm;
    }

    /** Anexa uma dica curta a um controle, tornando os atalhos descobríveis. */
    public static void tooltip(Node node, String text) {
        Tooltip.install(node, new Tooltip(text));
    }

    public static Optional<String> prompt(String title, String header, String initial) {
        TextInputDialog dialog = new TextInputDialog(initial);
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        dialog.setContentText(null);
        applyStyle(dialog.getDialogPane().getScene());
        return dialog.showAndWait();
    }

    private static void applyStyle(Scene scene) {
        if (scene != null && stylesheet != null) {
            scene.getStylesheets().add(stylesheet);
        }
    }

    public static void applyStyleTo(Dialog<?> dialog) {
        applyStyle(dialog.getDialogPane().getScene());
    }

    public static void applyStyleTo(Window window) {
        if (window instanceof javafx.stage.Stage) {
            Scene scene = ((javafx.stage.Stage) window).getScene();
            applyStyle(scene);
        }
    }

    /** Formata data ISO do Git para o padrão local; em caso de falha retorna o texto original. */
    public static String formatDate(String iso) {
        if (iso == null || iso.trim().isEmpty()) {
            return "";
        }
        try {
            return OffsetDateTime.parse(iso.trim()).format(FORMATTER);
        } catch (Exception e) {
            return iso;
        }
    }

    /** Formata timestamp em millis. */
    public static String formatTimestamp(long millis) {
        if (millis <= 0) {
            return "";
        }
        return FORMATTER.format(java.time.Instant.ofEpochMilli(millis)
                .atZone(java.time.ZoneId.systemDefault()));
    }
}
