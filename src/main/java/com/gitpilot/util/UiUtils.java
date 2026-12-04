package com.gitpilot.util;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Tooltip;
import javafx.stage.Window;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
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
        alert.setOnShown(e -> tooltip(alert.getDialogPane(), ButtonType.OK,
                "Fechar esta mensagem."));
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
        alert.setOnShown(e -> {
            tooltip(alert.getDialogPane(), confirm, "Executar a ação e fechar a janela.");
            tooltip(alert.getDialogPane(), cancel, "Cancelar sem fazer alterações.");
        });
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == confirm;
    }

    /** Anexa uma explicação legível ao controle exibida ao passar o mouse. */
    public static void tooltip(Node node, String text) {
        setTooltip(node, text);
    }

    /** Cria/atualiza uma dica já ancorada no controle pelo {@link PopupFixer}. */
    public static void setTooltip(Node node, String text) {
        if (node == null) {
            return;
        }
        String value = text == null ? "" : text;
        Object existing = node.getProperties().get(TOOLTIP_KEY);
        if (existing instanceof Tooltip) {
            ((Tooltip) existing).setText(value);
            return;
        }
        Tooltip tip = new Tooltip(value);
        tip.setWrapText(true);
        tip.setPrefWidth(300);
        tip.setMaxWidth(340);
        PopupFixer.watch(tip);
        Tooltip.install(node, tip);
        node.getProperties().put(TOOLTIP_KEY, tip);
    }

    private static final String TOOLTIP_KEY = "gitpilot.tooltip";

    /** Anexa uma explicação a um botão de diálogo (Confirmar, Cancelar, etc.). */
    public static void tooltip(DialogPane pane, ButtonType type, String text) {
        Node button = pane.lookupButton(type);
        if (button != null) {
            tooltip(button, text);
        }
    }

    public static Optional<String> prompt(String title, String header, String initial) {
        TextInputDialog dialog = new TextInputDialog(initial);
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        dialog.setContentText(null);
        applyStyle(dialog.getDialogPane().getScene());
        dialog.setOnShown(e -> {
            tooltip(dialog.getDialogPane(), ButtonType.OK, "Salvar o texto informado.");
            tooltip(dialog.getDialogPane(), ButtonType.CANCEL, "Cancelar sem salvar.");
        });
        return dialog.showAndWait();
    }

    private static void applyStyle(Scene scene) {
        if (scene != null) {
            PopupFixer.watchScene(scene);
            if (stylesheet != null) {
                scene.getStylesheets().add(stylesheet);
            }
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

    /** Data relativa no estilo Gitea: "agora", "há 5 min", "ontem", "há 3 dias". */
    public static String formatRelativeDate(String iso) {
        if (iso == null || iso.trim().isEmpty()) {
            return "";
        }
        try {
            java.time.LocalDateTime then = OffsetDateTime.parse(iso.trim())
                    .atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            long minutes = Duration.between(then, now).toMinutes();
            if (minutes < 0) {
                return formatDate(iso);
            }
            if (minutes < 1) {
                return "agora";
            }
            if (minutes < 60) {
                return "há " + minutes + " min";
            }
            long hours = minutes / 60;
            if (hours < 24) {
                return "há " + hours + (hours == 1 ? " hora" : " horas");
            }
            long days = ChronoUnit.DAYS.between(then.toLocalDate(), now.toLocalDate());
            if (days == 1) {
                return "ontem";
            }
            if (days < 7) {
                return "há " + days + " dias";
            }
            if (days < 30) {
                return "há " + (days / 7) + (days < 14 ? " semana" : " semanas");
            }
            if (days < 365) {
                return "há " + (days / 30) + (days < 60 ? " mês" : " meses");
            }
            long years = days / 365;
            return "há " + years + (years == 1 ? " ano" : " anos");
        } catch (Exception e) {
            return formatDate(iso);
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
