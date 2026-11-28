package com.gitpilot.util;

import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.PopupControl;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.stage.PopupWindow;
import javafx.stage.Screen;

import java.lang.reflect.Field;

/**
 * Mantém os popups do JavaFX (tooltips, listas de ComboBox e menus de contexto)
 * ancorados no controle que os abriu.
 *
 * <p>Ambientes Windows com escala de DPI ou múltiplos monitores podem fazer o
 * JavaFX 8 posicionar essas janelas secundárias no centro da tela. Este
 * utilitário reposiciona o popup logo após ele aparecer, usando as coordenadas
 * de tela do controle dono.</p>
 */
public final class PopupFixer {

    private static final String WATCHED = "gitpilot.popupFixer.watched";
    private static final long CLICK_VALIDADE_NS = 2_000_000_000L;

    private static double lastClickX = Double.NaN;
    private static double lastClickY = Double.NaN;
    private static long lastClickTime;

    private PopupFixer() {
    }

    /** Registra a posição do mouse para ancorar menus de contexto no clique. */
    public static void watchScene(Scene scene) {
        if (scene == null || scene.getProperties().containsKey(WATCHED)) {
            return;
        }
        scene.getProperties().put(WATCHED, Boolean.TRUE);
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            lastClickX = event.getScreenX();
            lastClickY = event.getScreenY();
            lastClickTime = System.nanoTime();
        });
    }

    /** Observa um tooltip ou menu de contexto já criado. */
    public static void watch(PopupControl popup) {
        if (popup == null || popup.getProperties().containsKey(WATCHED)) {
            return;
        }
        popup.getProperties().put(WATCHED, Boolean.TRUE);
        popup.showingProperty().addListener((obs, wasShowing, showing) -> {
            if (showing) {
                Platform.runLater(() -> place(popup, popup.getOwnerNode()));
            }
        });
    }

    /**
     * Observa a lista suspensa de um ComboBox. O popup é criado pelo skin na
     * primeira abertura, por isso a consulta é feita quando o combo começa a
     * aparecer.
     */
    public static void watchComboBox(ComboBoxBase<?> combo) {
        if (combo == null || combo.getProperties().containsKey(WATCHED)) {
            return;
        }
        combo.getProperties().put(WATCHED, Boolean.TRUE);
        combo.showingProperty().addListener((obs, wasShowing, showing) -> {
            if (!showing) {
                return;
            }
            // O popup é criado pelo skin durante show(); esperar o fim do evento
            // evita reentrar na criação do skin enquanto ele está em andamento.
            Platform.runLater(() -> {
                PopupControl popup = popupOf(combo);
                if (popup != null) {
                    watch(popup);
                    place(popup, combo);
                }
            });
        });
    }

    private static PopupControl popupOf(ComboBoxBase<?> combo) {
        Object skin = combo.getSkin();
        if (skin == null) {
            return null;
        }
        Class<?> type = skin.getClass();
        while (type != null && type != Object.class) {
            try {
                Field field = type.getDeclaredField("popup");
                field.setAccessible(true);
                Object value = field.get(skin);
                if (value instanceof PopupControl) {
                    return (PopupControl) value;
                }
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    private static void place(PopupWindow popup, Node ownerFallback) {
        if (!popup.isShowing()) {
            return;
        }
        // Popups de ComboBox não informam ownerNode; usamos o próprio combo.
        Node owner = popup.getOwnerNode() == null ? ownerFallback : popup.getOwnerNode();
        if (owner == null || owner.getScene() == null || !owner.isVisible()) {
            return;
        }

        Bounds bounds;
        try {
            bounds = owner.localToScreen(owner.getLayoutBounds());
        } catch (RuntimeException e) {
            return;
        }
        if (bounds == null) {
            return;
        }

        double width = popup.getWidth();
        double height = popup.getHeight();
        double x;
        double y;

        boolean tooltip = popup instanceof Tooltip;
        boolean combo = owner instanceof ComboBoxBase;
        boolean contextMenu = popup instanceof ContextMenu;
        boolean recentClick = Double.isFinite(lastClickX)
                && System.nanoTime() - lastClickTime < CLICK_VALIDADE_NS;

        if (contextMenu && !combo && recentClick) {
            x = lastClickX;
            y = lastClickY;
        } else if (tooltip) {
            x = bounds.getMaxX() + 6;
            y = bounds.getMaxY() + 4;
        } else {
            x = bounds.getMinX();
            y = bounds.getMaxY() + 2;
        }

        Rectangle2D screen = screenFor(bounds);
        if (screen != null && width > 0 && height > 0) {
            if (tooltip && x + width > screen.getMaxX() - 4) {
                x = bounds.getMinX() - width - 6;
            }
            if (y + height > screen.getMaxY() - 4) {
                double above = bounds.getMinY() - height - 2;
                y = above >= screen.getMinY() + 4 ? above
                        : screen.getMaxY() - height - 4;
            }
            x = clamp(x, screen.getMinX() + 4, screen.getMaxX() - width - 4);
            y = clamp(y, screen.getMinY() + 4, screen.getMaxY() - height - 4);
        }

        // PopupWindow posiciona a janela pelo âncora, não por x/y.
        popup.setAnchorLocation(PopupWindow.AnchorLocation.WINDOW_TOP_LEFT);
        popup.setAnchorX(x);
        popup.setAnchorY(y);
    }

    private static double clamp(double value, double min, double max) {
        if (max < min) {
            return min;
        }
        return Math.max(min, Math.min(value, max));
    }

    private static Rectangle2D screenFor(Bounds bounds) {
        try {
            for (Screen screen : Screen.getScreensForRectangle(new Rectangle2D(
                    bounds.getMinX(), bounds.getMinY(),
                    Math.max(bounds.getWidth(), 1), Math.max(bounds.getHeight(), 1)))) {
                return screen.getVisualBounds();
            }
        } catch (RuntimeException e) {
            // Ambiente sem tela (testes headless): mantém as coordenadas calculadas.
        }
        Screen primary = Screen.getPrimary();
        return primary == null ? null : primary.getVisualBounds();
    }
}
